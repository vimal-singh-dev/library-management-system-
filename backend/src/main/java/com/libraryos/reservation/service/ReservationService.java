package com.libraryos.reservation.service;

import com.libraryos.catalog.domain.BookTitle;
import com.libraryos.catalog.repository.BookEditionRepository;
import com.libraryos.catalog.repository.BookTitleRepository;
import com.libraryos.circulation.domain.BorrowingPolicy;
import com.libraryos.circulation.repository.BorrowingPolicyRepository;
import com.libraryos.iam.domain.User;
import com.libraryos.iam.repository.UserRepository;
import com.libraryos.inventory.domain.BookCopy;
import com.libraryos.inventory.domain.CopyStateHistory;
import com.libraryos.inventory.repository.BookCopyRepository;
import com.libraryos.inventory.repository.CopyStateHistoryRepository;
import com.libraryos.membership.domain.Member;
import com.libraryos.membership.repository.MemberRepository;
import com.libraryos.reservation.domain.Reservation;
import com.libraryos.reservation.domain.ReservationAllocation;
import com.libraryos.reservation.repository.ReservationAllocationRepository;
import com.libraryos.reservation.repository.ReservationRepository;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.exception.ConflictException;
import com.libraryos.shared.exception.ForbiddenOperationException;
import com.libraryos.shared.exception.ResourceNotFoundException;
import com.libraryos.shared.port.OutboxPort;
import com.libraryos.shared.security.SecurityUtils;
import com.libraryos.shared.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final ReservationAllocationRepository allocationRepository;
    private final BookCopyRepository copyRepository;
    private final CopyStateHistoryRepository copyHistoryRepository;
    private final BookEditionRepository editionRepository;
    private final BookTitleRepository titleRepository;
    private final MemberRepository memberRepository;
    private final UserRepository userRepository;
    private final BorrowingPolicyRepository policyRepository;
    private final OutboxPort outboxPort;
    private final AuditService auditService;

    public ReservationService(
            ReservationRepository reservationRepository,
            ReservationAllocationRepository allocationRepository,
            BookCopyRepository copyRepository,
            CopyStateHistoryRepository copyHistoryRepository,
            BookEditionRepository editionRepository,
            BookTitleRepository titleRepository,
            MemberRepository memberRepository,
            UserRepository userRepository,
            BorrowingPolicyRepository policyRepository,
            OutboxPort outboxPort,
            AuditService auditService
    ) {
        this.reservationRepository = reservationRepository;
        this.allocationRepository = allocationRepository;
        this.copyRepository = copyRepository;
        this.copyHistoryRepository = copyHistoryRepository;
        this.editionRepository = editionRepository;
        this.titleRepository = titleRepository;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.policyRepository = policyRepository;
        this.outboxPort = outboxPort;
        this.auditService = auditService;
    }

    public record ReservationDto(
            UUID id,
            UUID titleId,
            String bookTitle,
            UUID branchId,
            UUID memberId,
            String status,
            int queuePosition,
            Instant queuedAt,
            Instant expiresAt,
            UUID allocatedCopyId
    ) {}

    @Transactional
    public ReservationDto placeReservation(UUID titleId, UUID branchId, UUID targetMemberId) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        Member member = resolveMember(actor, targetMemberId);
        if (!"ACTIVE".equals(member.getStatus())) {
            throw new ConflictException("MEMBER_NOT_ACTIVE", "Only active members can place reservations.");
        }
        UUID effectiveBranch = branchId != null ? branchId : member.getBranchId();

        BookTitle title = titleRepository.findById(titleId)
                .orElseThrow(() -> new ResourceNotFoundException("Book title not found"));
        SecurityUtils.assertInstitutionAccess(title.getInstitutionId());

        if (reservationRepository.existsByTitleIdAndBranchIdAndMemberIdAndStatusIn(
                titleId, effectiveBranch, member.getId(), List.of("WAITING", "ALLOCATED"))) {
            throw new ConflictException("DUPLICATE_RESERVATION", "Member already has an active reservation for this title at this branch.");
        }

        int priority = "FACULTY".equals(member.getMemberType()) ? 10 : 0;
        Reservation r = new Reservation();
        r.setInstitutionId(title.getInstitutionId());
        r.setBranchId(effectiveBranch);
        r.setTitleId(titleId);
        r.setMemberId(member.getId());
        r.setStatus("WAITING");
        r.setPriorityScore(priority);
        Reservation saved = reservationRepository.save(r);

        // If an AVAILABLE copy already exists at this branch, allocate it atomically immediately
        List<BookCopy> availableCopies = copyRepository.findByBranchIdAndStatus(effectiveBranch, "AVAILABLE").stream()
                .filter(c -> copyBelongsToTitle(c, titleId))
                .toList();
        if (!availableCopies.isEmpty()) {
            BookCopy lockedCopy = copyRepository.findByIdForUpdate(availableCopies.get(0).getId()).orElse(null);
            if (lockedCopy != null && "AVAILABLE".equals(lockedCopy.getStatus())) {
                allocateCopyToReservation(saved, lockedCopy, title);
            }
        } else {
            User u = userRepository.findById(member.getUserId()).orElse(null);
            if (u != null) {
                int pos = computeQueuePosition(saved);
                outboxPort.publish(title.getInstitutionId(), "RESERVATION", saved.getId().toString(),
                        "RESERVATION_CONFIRMED", "res-conf-" + saved.getId(),
                        Map.of("userId", u.getId().toString(), "email", u.getEmail(),
                                "title", title.getTitle(), "position", pos, "branch", effectiveBranch.toString()));
            }
        }

        auditService.log("RESERVATION_PLACED", "RESERVATION", saved.getId().toString(),
                Map.of("titleId", titleId.toString(), "memberId", member.getId().toString()));
        return toDto(saved);
    }

    /**
     * Atomically allocates a returned/available copy to the next WAITING reservation in queue.
     * Returns true if the copy was allocated to a reservation (copy becomes RESERVED).
     */
    @Transactional
    public boolean allocateNextInQueue(UUID titleId, UUID branchId, BookCopy lockedCopy) {
        List<Reservation> waiting = reservationRepository.findWaitingQueueForUpdate(titleId, branchId);
        if (waiting.isEmpty()) {
            return false;
        }
        Reservation next = waiting.get(0);
        BookTitle title = titleRepository.findById(titleId).orElse(null);
        allocateCopyToReservation(next, lockedCopy, title);
        return true;
    }

    @Transactional
    public void cancelReservation(UUID reservationId) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        Reservation r = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
        SecurityUtils.assertInstitutionAccess(r.getInstitutionId());
        Member member = memberRepository.findById(r.getMemberId()).orElseThrow();
        if (!actor.hasPermission("RESERVATION_WRITE") || (!actor.hasRole("LIBRARIAN") && !actor.hasRole("LIBRARY_ADMIN") && !actor.hasRole("SUPER_ADMIN") && !member.getUserId().equals(actor.getUserId()))) {
            throw new ForbiddenOperationException("Cannot cancel another member's reservation.");
        }
        if (!"WAITING".equals(r.getStatus()) && !"ALLOCATED".equals(r.getStatus())) {
            throw new ConflictException("RESERVATION_NOT_CANCELLABLE", "Reservation is already " + r.getStatus());
        }

        boolean wasAllocated = "ALLOCATED".equals(r.getStatus());
        r.setStatus("CANCELLED");
        r.setCancelledAt(Instant.now());
        reservationRepository.save(r);

        if (wasAllocated) {
            releaseAllocationAndPromoteNext(r);
        }
        auditService.log("RESERVATION_CANCELLED", "RESERVATION", reservationId.toString(), Map.of());
    }

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void expireOverdueAllocations() {
        List<Reservation> expired = reservationRepository.findByStatusAndExpiresAtBefore("ALLOCATED", Instant.now());
        for (Reservation r : expired) {
            r.setStatus("EXPIRED");
            reservationRepository.save(r);
            releaseAllocationAndPromoteNext(r);

            Member m = memberRepository.findById(r.getMemberId()).orElse(null);
            BookTitle title = titleRepository.findById(r.getTitleId()).orElse(null);
            if (m != null && title != null) {
                userRepository.findById(m.getUserId()).ifPresent(u ->
                        outboxPort.publish(r.getInstitutionId(), "RESERVATION", r.getId().toString(),
                                "RESERVATION_EXPIRED", "res-exp-" + r.getId(),
                                Map.of("userId", u.getId().toString(), "email", u.getEmail(), "title", title.getTitle())));
            }
        }
    }

    @Transactional(readOnly = true)
    public Page<ReservationDto> listMyReservations(Pageable pageable) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        Member member = memberRepository.findByUserId(actor.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Member profile not found"));
        return reservationRepository.findByMemberIdOrderByQueuedAtDesc(member.getId(), pageable).map(this::toDto);
    }

    @Transactional(readOnly = true)
    public Page<ReservationDto> listAllReservations(Pageable pageable) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        return reservationRepository.findByInstitutionIdOrderByQueuedAtDesc(actor.getInstitutionId(), pageable).map(this::toDto);
    }

    private void allocateCopyToReservation(Reservation r, BookCopy lockedCopy, BookTitle title) {
        Member member = memberRepository.findById(r.getMemberId()).orElseThrow();
        int pickupHours = policyRepository
                .findByInstitutionIdAndMemberTypeAndResourceType(r.getInstitutionId(), member.getMemberType(), "BOOK")
                .map(BorrowingPolicy::getReservationPickupHours)
                .orElse(48);

        Instant deadline = Instant.now().plus(pickupHours, ChronoUnit.HOURS);
        r.setStatus("ALLOCATED");
        r.setExpiresAt(deadline);
        reservationRepository.save(r);

        ReservationAllocation alloc = new ReservationAllocation();
        alloc.setReservationId(r.getId());
        alloc.setCopyId(lockedCopy.getId());
        alloc.setPickupDeadline(deadline);
        allocationRepository.save(alloc);

        String prev = lockedCopy.getStatus();
        lockedCopy.setStatus("RESERVED");
        lockedCopy.setUpdatedAt(Instant.now());
        copyRepository.save(lockedCopy);

        CopyStateHistory h = new CopyStateHistory();
        h.setCopyId(lockedCopy.getId());
        h.setFromStatus(prev);
        h.setToStatus("RESERVED");
        h.setReason("Allocated to reservation " + r.getId());
        copyHistoryRepository.save(h);

        userRepository.findById(member.getUserId()).ifPresent(u ->
                outboxPort.publish(r.getInstitutionId(), "RESERVATION", r.getId().toString(),
                        "RESERVED_BOOK_AVAILABLE", "res-avail-" + r.getId(),
                        Map.of("userId", u.getId().toString(), "email", u.getEmail(),
                                "title", title != null ? title.getTitle() : "Book",
                                "accession", lockedCopy.getAccessionNumber(),
                                "pickupDeadline", deadline.toString())));
    }

    private void releaseAllocationAndPromoteNext(Reservation r) {
        allocationRepository.findByReservationId(r.getId()).ifPresent(alloc -> {
            alloc.setReleasedAt(Instant.now());
            allocationRepository.save(alloc);

            BookCopy copy = copyRepository.findByIdForUpdate(alloc.getCopyId()).orElse(null);
            if (copy != null && "RESERVED".equals(copy.getStatus())) {
                boolean promoted = allocateNextInQueue(r.getTitleId(), r.getBranchId(), copy);
                if (!promoted) {
                    copy.setStatus("AVAILABLE");
                    copy.setUpdatedAt(Instant.now());
                    copyRepository.save(copy);
                }
            }
        });
    }

    private boolean copyBelongsToTitle(BookCopy copy, UUID titleId) {
        return editionRepository.findById(copy.getEditionId())
                .map(ed -> ed.getTitleId().equals(titleId))
                .orElse(false);
    }

    private int computeQueuePosition(Reservation r) {
        if (!"WAITING".equals(r.getStatus())) return 0;
        List<Reservation> queue = reservationRepository
                .findByTitleIdAndBranchIdAndStatusOrderByPriorityScoreDescQueuedAtAsc(
                        r.getTitleId(), r.getBranchId(), "WAITING");
        for (int i = 0; i < queue.size(); i++) {
            if (queue.get(i).getId().equals(r.getId())) {
                return i + 1;
            }
        }
        return 0;
    }

    private ReservationDto toDto(Reservation r) {
        String bookTitle = titleRepository.findById(r.getTitleId()).map(BookTitle::getTitle).orElse("Book");
        UUID copyId = allocationRepository.findByReservationId(r.getId())
                .filter(a -> a.getReleasedAt() == null)
                .map(ReservationAllocation::getCopyId)
                .orElse(null);
        return new ReservationDto(r.getId(), r.getTitleId(), bookTitle, r.getBranchId(),
                r.getMemberId(), r.getStatus(), computeQueuePosition(r),
                r.getQueuedAt(), r.getExpiresAt(), copyId);
    }

    private Member resolveMember(UserPrincipal actor, UUID targetMemberId) {
        if (targetMemberId != null && (actor.hasRole("LIBRARIAN") || actor.hasRole("LIBRARY_ADMIN") || actor.hasRole("SUPER_ADMIN"))) {
            return memberRepository.findById(targetMemberId).orElseThrow(() -> new ResourceNotFoundException("Member not found"));
        }
        return memberRepository.findByUserId(actor.getUserId()).orElseThrow(() -> new ResourceNotFoundException("Member profile not found"));
    }
}
