package com.libraryos.circulation.service;

import com.libraryos.catalog.domain.BookEdition;
import com.libraryos.catalog.domain.BookTitle;
import com.libraryos.catalog.repository.BookEditionRepository;
import com.libraryos.catalog.repository.BookTitleRepository;
import com.libraryos.circulation.domain.*;
import com.libraryos.circulation.repository.*;
import com.libraryos.finance.domain.Fine;
import com.libraryos.finance.repository.FineRepository;
import com.libraryos.finance.service.FinanceService;
import com.libraryos.iam.domain.Institution;
import com.libraryos.iam.domain.User;
import com.libraryos.iam.repository.InstitutionRepository;
import com.libraryos.iam.repository.UserRepository;
import com.libraryos.inventory.domain.BookCopy;
import com.libraryos.inventory.domain.CopyStateHistory;
import com.libraryos.inventory.repository.BookCopyRepository;
import com.libraryos.inventory.repository.CopyStateHistoryRepository;
import com.libraryos.membership.domain.Member;
import com.libraryos.membership.domain.Membership;
import com.libraryos.membership.repository.MemberRepository;
import com.libraryos.membership.repository.MembershipRepository;
import com.libraryos.reservation.domain.Reservation;
import com.libraryos.reservation.domain.ReservationAllocation;
import com.libraryos.reservation.repository.ReservationAllocationRepository;
import com.libraryos.reservation.repository.ReservationRepository;
import com.libraryos.reservation.service.ReservationService;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.exception.BusinessException;
import com.libraryos.shared.exception.ConflictException;
import com.libraryos.shared.exception.ForbiddenOperationException;
import com.libraryos.shared.exception.ResourceNotFoundException;
import com.libraryos.shared.port.OutboxPort;
import com.libraryos.shared.security.SecurityUtils;
import com.libraryos.shared.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class CirculationService {

    private final LoanRepository loanRepository;
    private final LoanRenewalRepository renewalRepository;
    private final BorrowingPolicyRepository policyRepository;
    private final HolidayRepository holidayRepository;
    private final BookCopyRepository copyRepository;
    private final CopyStateHistoryRepository copyHistoryRepository;
    private final BookEditionRepository editionRepository;
    private final BookTitleRepository titleRepository;
    private final MemberRepository memberRepository;
    private final MembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final InstitutionRepository institutionRepository;
    private final FineRepository fineRepository;
    private final ReservationRepository reservationRepository;
    private final ReservationAllocationRepository allocationRepository;
    private final DueDateCalculator dueDateCalculator;
    private final FinanceService financeService;
    private final ReservationService reservationService;
    private final OutboxPort outboxPort;
    private final AuditService auditService;

    public CirculationService(
            LoanRepository loanRepository,
            LoanRenewalRepository renewalRepository,
            BorrowingPolicyRepository policyRepository,
            HolidayRepository holidayRepository,
            BookCopyRepository copyRepository,
            CopyStateHistoryRepository copyHistoryRepository,
            BookEditionRepository editionRepository,
            BookTitleRepository titleRepository,
            MemberRepository memberRepository,
            MembershipRepository membershipRepository,
            UserRepository userRepository,
            InstitutionRepository institutionRepository,
            FineRepository fineRepository,
            ReservationRepository reservationRepository,
            ReservationAllocationRepository allocationRepository,
            DueDateCalculator dueDateCalculator,
            FinanceService financeService,
            ReservationService reservationService,
            OutboxPort outboxPort,
            AuditService auditService
    ) {
        this.loanRepository = loanRepository;
        this.renewalRepository = renewalRepository;
        this.policyRepository = policyRepository;
        this.holidayRepository = holidayRepository;
        this.copyRepository = copyRepository;
        this.copyHistoryRepository = copyHistoryRepository;
        this.editionRepository = editionRepository;
        this.titleRepository = titleRepository;
        this.memberRepository = memberRepository;
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
        this.institutionRepository = institutionRepository;
        this.fineRepository = fineRepository;
        this.reservationRepository = reservationRepository;
        this.allocationRepository = allocationRepository;
        this.dueDateCalculator = dueDateCalculator;
        this.financeService = financeService;
        this.reservationService = reservationService;
        this.outboxPort = outboxPort;
        this.auditService = auditService;
    }

    public record LoanDto(
            UUID id,
            String receiptNumber,
            UUID copyId,
            String accessionNumber,
            UUID titleId,
            String bookTitle,
            UUID branchId,
            UUID memberId,
            String memberCode,
            Instant issuedAt,
            Instant dueAt,
            Instant returnedAt,
            String status,
            int renewalCount,
            String issueCondition,
            String returnCondition,
            BigDecimal fineAssessed
    ) {}

    @Transactional
    public LoanDto issueBook(String copyCode, UUID memberId, String notes) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();

        // 1. Pessimistic lock on physical copy
        BookCopy copy = copyRepository.findByCodeForUpdate(actor.getInstitutionId(), copyCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Physical copy not found: " + copyCode));
        SecurityUtils.assertInstitutionAccess(copy.getInstitutionId());
        SecurityUtils.assertBranchOrAdminAccess(copy.getBranchId());

        // 2. Validate member status, expiry, borrowing limit, and unpaid fine threshold
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found"));
        SecurityUtils.assertInstitutionAccess(member.getInstitutionId());

        if (!"ACTIVE".equals(member.getStatus())) {
            throw new ConflictException("MEMBER_INELIGIBLE", "Member account is " + member.getStatus() + " and cannot borrow.");
        }
        Membership activeMembership = membershipRepository.findFirstByMemberIdAndStatusOrderByEndDateDesc(memberId, "ACTIVE")
                .orElse(null);
        if (activeMembership != null && activeMembership.getEndDate().isBefore(LocalDate.now())) {
            throw new ConflictException("MEMBERSHIP_EXPIRED", "Membership expired on " + activeMembership.getEndDate());
        }

        BookEdition edition = editionRepository.findById(copy.getEditionId()).orElseThrow();
        BookTitle title = titleRepository.findById(edition.getTitleId()).orElseThrow();
        BorrowingPolicy policy = resolvePolicy(actor.getInstitutionId(), member.getMemberType(), title.getResourceType());

        if ("REFERENCE".equals(title.getResourceType()) && !policy.isAllowReferenceBorrow()) {
            throw new ConflictException("REFERENCE_NON_CIRCULATING", "Reference materials cannot be issued outside the library.");
        }

        long activeLoanCount = loanRepository.countByMemberIdAndStatusIn(memberId, List.of("ACTIVE", "OVERDUE"));
        if (activeLoanCount >= policy.getMaxLoans()) {
            throw new ConflictException("BORROWING_LIMIT_REACHED",
                    "Member has reached maximum borrowing limit (" + policy.getMaxLoans() + ").");
        }

        BigDecimal unpaidFines = fineRepository.sumOutstandingByMember(memberId);
        if (unpaidFines.compareTo(policy.getMaxUnpaidFineLimit()) > 0) {
            throw new ConflictException("OUTSTANDING_FINES_EXCEEDED",
                    "Unpaid fines (" + unpaidFines + ") exceed allowed threshold (" + policy.getMaxUnpaidFineLimit() + ").");
        }

        // 3. Validate copy availability or reservation allocation to THIS member
        if ("RESERVED".equals(copy.getStatus())) {
            ReservationAllocation alloc = allocationRepository.findFirstByCopyIdAndReleasedAtIsNull(copy.getId())
                    .orElseThrow(() -> new ConflictException("COPY_RESERVED", "Copy is reserved for another member."));
            Reservation res = reservationRepository.findById(alloc.getReservationId()).orElseThrow();
            if (!res.getMemberId().equals(memberId)) {
                throw new ConflictException("COPY_RESERVED_FOR_OTHER", "This copy is held on reservation for another member.");
            }
            res.setStatus("FULFILLED");
            res.setFulfilledAt(Instant.now());
            reservationRepository.save(res);
            alloc.setReleasedAt(Instant.now());
            allocationRepository.save(alloc);
        } else if (!"AVAILABLE".equals(copy.getStatus())) {
            throw new ConflictException("COPY_NOT_AVAILABLE", "Copy cannot be issued; current state is " + copy.getStatus());
        }

        // 4. Compute holiday-aware due date
        Institution inst = institutionRepository.findById(actor.getInstitutionId()).orElseThrow();
        List<Holiday> holidays = holidayRepository.findApplicableHolidays(actor.getInstitutionId(), copy.getBranchId());
        Instant now = Instant.now();
        Instant dueAt = dueDateCalculator.calculateDueDate(now, policy.getLoanDurationDays(), inst.getTimezone(), holidays, true);

        Loan loan = new Loan();
        loan.setInstitutionId(actor.getInstitutionId());
        loan.setBranchId(copy.getBranchId());
        loan.setCopyId(copy.getId());
        loan.setMemberId(memberId);
        loan.setIssuedBy(actor.getUserId());
        loan.setIssuedAt(now);
        loan.setDueAt(dueAt);
        loan.setStatus("ACTIVE");
        loan.setIssueCondition(copy.getPhysicalCondition());
        loan.setReceiptNumber("LN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        loan.setNotes(notes);
        Loan savedLoan = loanRepository.save(loan);

        String prevStatus = copy.getStatus();
        copy.setStatus("ISSUED");
        copy.setUpdatedAt(now);
        copyRepository.save(copy);
        recordCopyHistory(copy.getId(), prevStatus, "ISSUED", "Issued via loan " + savedLoan.getReceiptNumber(), actor.getUserId());

        userRepository.findById(member.getUserId()).ifPresent(u ->
                outboxPort.publish(actor.getInstitutionId(), "LOAN", savedLoan.getId().toString(),
                        "BOOK_ISSUED", "loan-issue-" + savedLoan.getId(),
                        Map.of("userId", u.getId().toString(), "email", u.getEmail(),
                                "title", title.getTitle(), "accession", copy.getAccessionNumber(),
                                "dueDate", dueAt.toString(), "receipt", savedLoan.getReceiptNumber())));

        auditService.log("BOOK_ISSUED", "LOAN", savedLoan.getId().toString(),
                Map.of("copy", copy.getAccessionNumber(), "member", member.getMemberCode(), "receipt", savedLoan.getReceiptNumber()));
        return toDto(savedLoan, copy, title, member, BigDecimal.ZERO);
    }

    @Transactional
    public LoanDto returnBook(String copyCode, String returnCondition, String notes) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        BookCopy copy = copyRepository.findByCodeForUpdate(actor.getInstitutionId(), copyCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Physical copy not found: " + copyCode));
        SecurityUtils.assertInstitutionAccess(copy.getInstitutionId());
        SecurityUtils.assertBranchOrAdminAccess(copy.getBranchId());

        Loan loan = loanRepository.findActiveByCopyIdForUpdate(copy.getId())
                .orElseThrow(() -> new ConflictException("NO_ACTIVE_LOAN", "No active loan found for copy " + copy.getAccessionNumber()));

        Member member = memberRepository.findById(loan.getMemberId()).orElseThrow();
        BookEdition edition = editionRepository.findById(copy.getEditionId()).orElseThrow();
        BookTitle title = titleRepository.findById(edition.getTitleId()).orElseThrow();
        BorrowingPolicy policy = resolvePolicy(actor.getInstitutionId(), member.getMemberType(), title.getResourceType());
        List<Holiday> holidays = holidayRepository.findApplicableHolidays(actor.getInstitutionId(), copy.getBranchId());

        Instant returnedAt = Instant.now();
        Fine fine = financeService.assessOverdueFineIfApplicable(loan, returnedAt, policy, holidays);
        BigDecimal fineAmount = fine != null ? fine.getAmount() : BigDecimal.ZERO;

        String cond = (returnCondition != null && !returnCondition.isBlank())
                ? returnCondition.trim().toUpperCase()
                : copy.getPhysicalCondition();

        loan.setReturnedAt(returnedAt);
        loan.setReturnedTo(actor.getUserId());
        loan.setReturnCondition(cond);
        loan.setStatus("RETURNED");
        if (notes != null) loan.setNotes(notes);
        Loan savedLoan = loanRepository.save(loan);

        String prevCopyStatus = copy.getStatus();
        copy.setPhysicalCondition(cond);
        copy.setUpdatedAt(returnedAt);

        if ("DAMAGED".equals(cond)) {
            copy.setStatus("DAMAGED");
            copyRepository.save(copy);
            recordCopyHistory(copy.getId(), prevCopyStatus, "DAMAGED", "Returned damaged on loan " + loan.getReceiptNumber(), actor.getUserId());
        } else {
            boolean allocated = reservationService.allocateNextInQueue(title.getId(), copy.getBranchId(), copy);
            if (!allocated) {
                copy.setStatus("AVAILABLE");
                copyRepository.save(copy);
                recordCopyHistory(copy.getId(), prevCopyStatus, "AVAILABLE", "Returned via loan " + loan.getReceiptNumber(), actor.getUserId());
            }
        }

        userRepository.findById(member.getUserId()).ifPresent(u ->
                outboxPort.publish(actor.getInstitutionId(), "LOAN", savedLoan.getId().toString(),
                        "BOOK_RETURNED", "loan-return-" + savedLoan.getId(),
                        Map.of("userId", u.getId().toString(), "email", u.getEmail(),
                                "title", title.getTitle(), "accession", copy.getAccessionNumber(),
                                "condition", cond, "fineAmount", fineAmount.toPlainString())));

        auditService.log("BOOK_RETURNED", "LOAN", savedLoan.getId().toString(),
                Map.of("copy", copy.getAccessionNumber(), "condition", cond, "fine", fineAmount.toPlainString()));
        return toDto(savedLoan, copy, title, member, fineAmount);
    }

    @Transactional
    public LoanDto renewLoan(UUID loanId, String reason) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        Loan loan = loanRepository.findByIdForUpdate(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan not found"));
        SecurityUtils.assertInstitutionAccess(loan.getInstitutionId());

        Member member = memberRepository.findById(loan.getMemberId()).orElseThrow();
        boolean isStaff = actor.hasPermission("CIRCULATION_ISSUE");
        if (!isStaff && !member.getUserId().equals(actor.getUserId())) {
            throw new ForbiddenOperationException("Cannot renew another member's loan.");
        }
        if (!"ACTIVE".equals(loan.getStatus()) && !"OVERDUE".equals(loan.getStatus())) {
            throw new ConflictException("LOAN_NOT_ACTIVE", "Only active loans can be renewed.");
        }
        if (!"ACTIVE".equals(member.getStatus())) {
            throw new ConflictException("MEMBER_INELIGIBLE", "Suspended or inactive members cannot renew loans.");
        }
        Membership activeMembership = membershipRepository.findFirstByMemberIdAndStatusOrderByEndDateDesc(member.getId(), "ACTIVE")
                .orElse(null);
        if (activeMembership != null && activeMembership.getEndDate().isBefore(LocalDate.now())) {
            throw new ConflictException("MEMBERSHIP_EXPIRED", "Expired membership cannot renew loans.");
        }

        BookCopy copy = copyRepository.findById(loan.getCopyId()).orElseThrow();
        BookEdition edition = editionRepository.findById(copy.getEditionId()).orElseThrow();
        BookTitle title = titleRepository.findById(edition.getTitleId()).orElseThrow();
        BorrowingPolicy policy = resolvePolicy(loan.getInstitutionId(), member.getMemberType(), title.getResourceType());

        if (loan.getRenewalCount() >= policy.getMaxRenewals()) {
            throw new ConflictException("MAX_RENEWALS_REACHED", "Maximum renewals (" + policy.getMaxRenewals() + ") reached.");
        }

        BigDecimal unpaidFines = fineRepository.sumOutstandingByMember(member.getId());
        if (unpaidFines.compareTo(policy.getMaxUnpaidFineLimit()) > 0) {
            throw new ConflictException("OUTSTANDING_FINES_EXCEEDED", "Pay outstanding fines before renewing.");
        }

        long waitingReservations = reservationRepository.countByTitleIdAndBranchIdAndStatus(
                title.getId(), loan.getBranchId(), "WAITING");
        if (waitingReservations > 0) {
            throw new ConflictException("RESERVATION_CONFLICT",
                    "Renewal blocked: another member has an active reservation for this title.");
        }

        Institution inst = institutionRepository.findById(loan.getInstitutionId()).orElseThrow();
        List<Holiday> holidays = holidayRepository.findApplicableHolidays(loan.getInstitutionId(), loan.getBranchId());
        Instant previousDue = loan.getDueAt();
        Instant base = previousDue.isAfter(Instant.now()) ? previousDue : Instant.now();
        Instant nextDue = dueDateCalculator.calculateDueDate(base, policy.getRenewalDurationDays(), inst.getTimezone(), holidays, true);

        loan.setDueAt(nextDue);
        loan.setRenewalCount(loan.getRenewalCount() + 1);
        loan.setStatus("ACTIVE");
        Loan saved = loanRepository.save(loan);

        LoanRenewal renewal = new LoanRenewal();
        renewal.setLoanId(saved.getId());
        renewal.setRenewedBy(actor.getUserId());
        renewal.setPreviousDueAt(previousDue);
        renewal.setNewDueAt(nextDue);
        renewal.setReason(reason);
        renewalRepository.save(renewal);

        auditService.log("LOAN_RENEWED", "LOAN", saved.getId().toString(),
                Map.of("renewalCount", saved.getRenewalCount(), "newDueAt", nextDue.toString()));
        return toDto(saved, copy, title, member, BigDecimal.ZERO);
    }

    @Scheduled(fixedDelay = 300000)
    @Transactional
    public void processOverdueAndReminders() {
        Instant now = Instant.now();
        List<Loan> newlyOverdue = loanRepository.findByStatusAndDueAtBefore("ACTIVE", now);
        for (Loan l : newlyOverdue) {
            l.setStatus("OVERDUE");
            loanRepository.save(l);

            Member m = memberRepository.findById(l.getMemberId()).orElse(null);
            BookCopy copy = copyRepository.findById(l.getCopyId()).orElse(null);
            if (m != null && copy != null) {
                BookEdition ed = editionRepository.findById(copy.getEditionId()).orElse(null);
                String titleStr = ed != null ? titleRepository.findById(ed.getTitleId()).map(BookTitle::getTitle).orElse("Book") : "Book";
                userRepository.findById(m.getUserId()).ifPresent(u ->
                        outboxPort.publish(l.getInstitutionId(), "LOAN", l.getId().toString(),
                                "OVERDUE_REMINDER", "overdue-" + l.getId(),
                                Map.of("userId", u.getId().toString(), "email", u.getEmail(),
                                        "title", titleStr, "accession", copy.getAccessionNumber(), "dueDate", l.getDueAt().toString())));
            }
        }

        List<Loan> dueSoon = loanRepository.findByStatusAndDueAtBetween("ACTIVE", now, now.plus(48, ChronoUnit.HOURS));
        for (Loan l : dueSoon) {
            Member m = memberRepository.findById(l.getMemberId()).orElse(null);
            BookCopy copy = copyRepository.findById(l.getCopyId()).orElse(null);
            if (m != null && copy != null) {
                BookEdition ed = editionRepository.findById(copy.getEditionId()).orElse(null);
                String titleStr = ed != null ? titleRepository.findById(ed.getTitleId()).map(BookTitle::getTitle).orElse("Book") : "Book";
                userRepository.findById(m.getUserId()).ifPresent(u ->
                        outboxPort.publish(l.getInstitutionId(), "LOAN", l.getId().toString(),
                                "UPCOMING_DUE_DATE", "due-soon-" + l.getId(),
                                Map.of("userId", u.getId().toString(), "email", u.getEmail(),
                                        "title", titleStr, "dueDate", l.getDueAt().toString())));
            }
        }
    }

    @Transactional(readOnly = true)
    public Page<LoanDto> listMyLoans(Pageable pageable) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        Member m = memberRepository.findByUserId(actor.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Member profile not found"));
        return loanRepository.findByMemberIdOrderByIssuedAtDesc(m.getId(), pageable).map(this::toDtoFromLoan);
    }

    @Transactional(readOnly = true)
    public Page<LoanDto> listInstitutionLoans(List<String> statuses, Pageable pageable) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        List<String> filter = (statuses == null || statuses.isEmpty()) ? List.of("ACTIVE", "OVERDUE") : statuses;
        return loanRepository.findByInstitutionIdAndStatusInOrderByDueAtAsc(actor.getInstitutionId(), filter, pageable)
                .map(this::toDtoFromLoan);
    }

    private BorrowingPolicy resolvePolicy(UUID institutionId, String memberType, String resourceType) {
        return policyRepository.findByInstitutionIdAndMemberTypeAndResourceType(institutionId, memberType, resourceType)
                .or(() -> policyRepository.findByInstitutionIdAndMemberTypeAndResourceType(institutionId, memberType, "BOOK"))
                .orElseGet(() -> {
                    BorrowingPolicy def = new BorrowingPolicy();
                    def.setInstitutionId(institutionId);
                    def.setMemberType(memberType);
                    def.setResourceType(resourceType);
                    return def;
                });
    }

    private void recordCopyHistory(UUID copyId, String fromStatus, String toStatus, String reason, UUID actorId) {
        CopyStateHistory h = new CopyStateHistory();
        h.setCopyId(copyId);
        h.setFromStatus(fromStatus);
        h.setToStatus(toStatus);
        h.setReason(reason);
        h.setChangedBy(actorId);
        copyHistoryRepository.save(h);
    }

    private LoanDto toDtoFromLoan(Loan loan) {
        BookCopy copy = copyRepository.findById(loan.getCopyId()).orElse(null);
        BookTitle title = null;
        if (copy != null) {
            BookEdition ed = editionRepository.findById(copy.getEditionId()).orElse(null);
            if (ed != null) title = titleRepository.findById(ed.getTitleId()).orElse(null);
        }
        Member member = memberRepository.findById(loan.getMemberId()).orElse(null);
        return toDto(loan, copy, title, member, BigDecimal.ZERO);
    }

    private LoanDto toDto(Loan loan, BookCopy copy, BookTitle title, Member member, BigDecimal fineAssessed) {
        return new LoanDto(
                loan.getId(),
                loan.getReceiptNumber(),
                loan.getCopyId(),
                copy != null ? copy.getAccessionNumber() : "",
                title != null ? title.getId() : null,
                title != null ? title.getTitle() : "Book",
                loan.getBranchId(),
                loan.getMemberId(),
                member != null ? member.getMemberCode() : "",
                loan.getIssuedAt(),
                loan.getDueAt(),
                loan.getReturnedAt(),
                loan.getStatus(),
                loan.getRenewalCount(),
                loan.getIssueCondition(),
                loan.getReturnCondition(),
                fineAssessed
        );
    }
}
