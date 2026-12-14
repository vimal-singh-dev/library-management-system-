package com.libraryos.seating.service;

import com.libraryos.membership.domain.Member;
import com.libraryos.membership.repository.MemberRepository;
import com.libraryos.seating.domain.*;
import com.libraryos.seating.dto.SeatingDtos.*;
import com.libraryos.seating.realtime.SeatingRealtimePublisher;
import com.libraryos.seating.repository.*;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.exception.BusinessException;
import com.libraryos.shared.exception.ConflictException;
import com.libraryos.shared.exception.ResourceNotFoundException;
import com.libraryos.shared.port.OutboxPort;
import com.libraryos.shared.security.SecurityUtils;
import com.libraryos.shared.security.UserPrincipal;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class AttendanceAndReservationService {

    private final SeatRepository seatRepository;
    private final MemberRepository memberRepository;
    private final SeatMembershipRepository seatMembershipRepository;
    private final SeatBookingOccurrenceRepository occurrenceRepository;
    private final SeatReservationRepository reservationRepository;
    private final BookingHoldRepository holdRepository;
    private final SeatWaitingListRepository waitingListRepository;
    private final MembershipCardRepository cardRepository;
    private final MembershipCardService cardService;
    private final AttendanceSessionRepository attendanceRepository;
    private final AttendanceCorrectionRepository correctionRepository;
    private final AuditService auditService;
    private final OutboxPort outboxPort;
    private final SeatingRealtimePublisher realtimePublisher;

    public AttendanceAndReservationService(
            SeatRepository seatRepository,
            MemberRepository memberRepository,
            SeatMembershipRepository seatMembershipRepository,
            SeatBookingOccurrenceRepository occurrenceRepository,
            SeatReservationRepository reservationRepository,
            BookingHoldRepository holdRepository,
            SeatWaitingListRepository waitingListRepository,
            MembershipCardRepository cardRepository,
            MembershipCardService cardService,
            AttendanceSessionRepository attendanceRepository,
            AttendanceCorrectionRepository correctionRepository,
            AuditService auditService,
            OutboxPort outboxPort,
            SeatingRealtimePublisher realtimePublisher
    ) {
        this.seatRepository = seatRepository;
        this.memberRepository = memberRepository;
        this.seatMembershipRepository = seatMembershipRepository;
        this.occurrenceRepository = occurrenceRepository;
        this.reservationRepository = reservationRepository;
        this.holdRepository = holdRepository;
        this.waitingListRepository = waitingListRepository;
        this.cardRepository = cardRepository;
        this.cardService = cardService;
        this.attendanceRepository = attendanceRepository;
        this.correctionRepository = correctionRepository;
        this.auditService = auditService;
        this.outboxPort = outboxPort;
        this.realtimePublisher = realtimePublisher;
    }

    @Transactional
    public SeatReservation createReservation(CreateReservationRequest req) {
        UserPrincipal principal = SecurityUtils.requirePrincipal();
        if (!req.desiredEndAt().isAfter(req.desiredStartAt())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_RANGE", "End time must be after start time");
        }
        Seat seat = seatRepository.findByIdForUpdate(req.seatId())
                .orElseThrow(() -> new ResourceNotFoundException("Seat not found"));
        SecurityUtils.assertInstitutionAccess(seat.getInstitutionId());
        if (!seat.isActive() || !"GOOD".equals(seat.getPhysicalCondition())) {
            throw new ConflictException("SEAT_UNAVAILABLE", "Seat cannot be reserved right now");
        }

        UUID memberId = req.memberId();
        if (memberId == null) {
            memberId = memberRepository.findByUserId(principal.getUserId())
                    .map(Member::getId)
                    .orElseThrow(() -> new ResourceNotFoundException("Member profile not found"));
        }

        if (!occurrenceRepository.findOverlappingOccurrences(seat.getId(), req.desiredStartAt(), req.desiredEndAt()).isEmpty()
                || !reservationRepository.findConflictingReservations(seat.getId(), req.desiredStartAt(), req.desiredEndAt()).isEmpty()) {
            throw new ConflictException("RESERVATION_CONFLICT", "Seat already booked or reserved in the requested window");
        }

        SeatReservation res = new SeatReservation();
        res.setInstitutionId(seat.getInstitutionId());
        res.setBranchId(seat.getBranchId());
        res.setSeatId(seat.getId());
        res.setMemberId(memberId);
        res.setShiftId(req.shiftId());
        res.setDesiredStartAt(req.desiredStartAt());
        res.setDesiredEndAt(req.desiredEndAt());
        res.setStatus(req.holdOnly() ? "HOLD" : "CONFIRMED");
        if (req.holdOnly()) {
            res.setHoldExpiresAt(Instant.now().plus(15, ChronoUnit.MINUTES));
        }
        res.setNotes(req.notes());
        SeatReservation saved = reservationRepository.save(res);

        if (req.holdOnly()) {
            BookingHold hold = new BookingHold();
            hold.setReservationId(saved.getId());
            hold.setSeatId(seat.getId());
            hold.setExpiresAt(saved.getHoldExpiresAt());
            holdRepository.save(hold);
        }

        realtimePublisher.publishBranchEvent(seat.getBranchId(), "RESERVATION_CREATED", seat.getId(), seat.getReadingRoomId(), saved.getStatus());
        return saved;
    }

    @Transactional
    public SeatReservation cancelReservation(UUID reservationId) {
        SeatReservation res = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
        SecurityUtils.assertInstitutionAccess(res.getInstitutionId());
        res.setStatus("CANCELLED");
        SeatReservation saved = reservationRepository.save(res);
        holdRepository.findByReservationId(reservationId).ifPresent(h -> {
            h.setReleasedAt(Instant.now());
            holdRepository.save(h);
        });
        realtimePublisher.publishBranchEvent(res.getBranchId(), "RESERVATION_EXPIRED", res.getSeatId(), null, "AVAILABLE");
        return saved;
    }

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void expireBookingHolds() {
        Instant now = Instant.now();
        for (SeatReservation holdRes : reservationRepository.findExpiredHolds(now)) {
            holdRes.setStatus("EXPIRED");
            reservationRepository.save(holdRes);
            holdRepository.findByReservationId(holdRes.getId()).ifPresent(h -> {
                h.setReleasedAt(now);
                holdRepository.save(h);
            });
            realtimePublisher.publishBranchEvent(holdRes.getBranchId(), "RESERVATION_EXPIRED", holdRes.getSeatId(), null, "AVAILABLE");
        }
    }

    @Transactional
    public SeatWaitingList joinWaitlist(UUID branchId, UUID readingRoomId, UUID preferredSeatId, UUID shiftId, UUID memberId) {
        UserPrincipal principal = SecurityUtils.requirePrincipal();
        UUID targetMember = memberId != null ? memberId
                : memberRepository.findByUserId(principal.getUserId()).map(Member::getId)
                .orElseThrow(() -> new ResourceNotFoundException("Member profile not found"));
        SeatWaitingList wl = new SeatWaitingList();
        wl.setInstitutionId(principal.getInstitutionId());
        wl.setBranchId(branchId);
        wl.setReadingRoomId(readingRoomId);
        wl.setPreferredSeatId(preferredSeatId);
        wl.setShiftId(shiftId);
        wl.setMemberId(targetMember);
        return waitingListRepository.save(wl);
    }

    @Transactional
    public AttendanceSession checkIn(CheckInRequest req) {
        UserPrincipal operator = SecurityUtils.requirePrincipal();
        UUID memberId = req.memberId();
        UUID seatId = req.seatId();
        UUID branchId = req.branchId() != null ? req.branchId() : operator.getBranchId();
        UUID seatMembershipId = null;
        UUID cardId = null;

        if (!req.visitor()) {
            if (req.qrToken() != null && !req.qrToken().isBlank()) {
                Map<String, Object> verified = cardService.verifyQrToken(req.qrToken().trim());
                cardId = (UUID) verified.get("cardId");
                memberId = (UUID) verified.get("memberId");
                if (seatId == null) seatId = (UUID) verified.get("seatId");
            } else if (req.cardNumber() != null && !req.cardNumber().isBlank()) {
                MembershipCard card = cardRepository.findByCardNumber(req.cardNumber().trim())
                        .orElseThrow(() -> new ResourceNotFoundException("Card not found"));
                Map<String, Object> verified = cardService.verifyQrToken(card.getQrToken());
                cardId = card.getId();
                memberId = (UUID) verified.get("memberId");
                if (seatId == null) seatId = (UUID) verified.get("seatId");
            }

            if (memberId == null) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "MEMBER_REQUIRED", "Member ID or valid membership card QR is required");
            }

            Member member = memberRepository.findById(memberId)
                    .orElseThrow(() -> new ResourceNotFoundException("Member not found"));
            SecurityUtils.assertInstitutionAccess(member.getInstitutionId());
            if (branchId == null) branchId = member.getBranchId();
            SecurityUtils.assertBranchOrAdminAccess(branchId);

            if (!"ACTIVE".equals(member.getStatus())) {
                throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "MEMBER_INACTIVE", "Member status is " + member.getStatus());
            }

            if (attendanceRepository.findFirstByMemberIdAndStatus(memberId, "ACTIVE").isPresent()) {
                throw new ConflictException("DUPLICATE_CHECK_IN", "Member already has an active check-in session");
            }

            List<SeatMembership> activeMemberships = seatMembershipRepository.findByMemberIdOrderByCreatedAtDesc(memberId).stream()
                    .filter(sm -> "ACTIVE".equals(sm.getStatus()) || "EXPIRING_SOON".equals(sm.getStatus()))
                    .toList();
            if (!activeMemberships.isEmpty()) {
                SeatMembership sm = activeMemberships.get(0);
                seatMembershipId = sm.getId();
                if (seatId == null) seatId = sm.getSeatId();
            }
        } else {
            if (branchId == null) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "BRANCH_REQUIRED", "Branch ID required for visitor check-in");
            }
            SecurityUtils.assertBranchOrAdminAccess(branchId);
        }

        AttendanceSession session = new AttendanceSession();
        session.setInstitutionId(operator.getInstitutionId());
        session.setBranchId(branchId);
        session.setMemberId(memberId);
        session.setSeatId(seatId);
        session.setSeatMembershipId(seatMembershipId);
        session.setCardId(cardId);
        session.setCheckInAt(Instant.now());
        session.setCheckInMethod(req.method() != null && !req.method().isBlank() ? req.method().toUpperCase() : "QR");
        session.setVisitor(req.visitor());
        session.setVisitorName(req.visitorName());
        session.setStatus("ACTIVE");
        session.setNotes(req.notes());
        session.setRecordedBy(operator.getUserId());

        AttendanceSession saved;
        try {
            saved = attendanceRepository.saveAndFlush(session);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("DUPLICATE_CHECK_IN", "Concurrent check-in detected for member");
        }

        auditService.log("ATTENDANCE_CHECK_IN", "AttendanceSession", saved.getId().toString(),
                Map.of("memberId", String.valueOf(memberId), "seatId", String.valueOf(seatId), "method", saved.getCheckInMethod()));
        realtimePublisher.publishBranchEvent(branchId, "MEMBER_CHECKED_IN", seatId, null, "OCCUPIED");
        return saved;
    }

    @Transactional
    public AttendanceSession checkOut(CheckOutRequest req) {
        AttendanceSession session = null;
        if (req.sessionId() != null) {
            session = attendanceRepository.findById(req.sessionId())
                    .orElseThrow(() -> new ResourceNotFoundException("Attendance session not found"));
        } else if (req.qrToken() != null && !req.qrToken().isBlank()) {
            MembershipCard card = cardRepository.findByQrToken(req.qrToken().trim())
                    .orElseThrow(() -> new ResourceNotFoundException("QR card not found"));
            session = attendanceRepository.findFirstByMemberIdAndStatus(card.getMemberId(), "ACTIVE")
                    .orElseThrow(() -> new ConflictException("NO_ACTIVE_SESSION", "No active attendance session found for card"));
        } else if (req.memberId() != null) {
            session = attendanceRepository.findFirstByMemberIdAndStatus(req.memberId(), "ACTIVE")
                    .orElseThrow(() -> new ConflictException("NO_ACTIVE_SESSION", "No active attendance session found for member"));
        }

        if (session == null || !"ACTIVE".equals(session.getStatus())) {
            throw new ConflictException("NO_ACTIVE_SESSION", "No active attendance session to check out");
        }
        SecurityUtils.assertInstitutionAccess(session.getInstitutionId());
        SecurityUtils.assertBranchOrAdminAccess(session.getBranchId());

        Instant now = Instant.now();
        session.setCheckOutAt(now);
        long mins = Math.max(1, ChronoUnit.MINUTES.between(session.getCheckInAt(), now));
        session.setDurationMinutes((int) mins);
        session.setStatus("CHECKED_OUT");
        AttendanceSession saved = attendanceRepository.save(session);

        auditService.log("ATTENDANCE_CHECK_OUT", "AttendanceSession", saved.getId().toString(),
                Map.of("durationMinutes", mins));
        realtimePublisher.publishBranchEvent(session.getBranchId(), "MEMBER_CHECKED_OUT", session.getSeatId(), null, "ASSIGNED");
        return saved;
    }

    @Transactional
    public AttendanceSession correctAttendance(UUID sessionId, AttendanceCorrectionRequest req) {
        UserPrincipal operator = SecurityUtils.requirePrincipal();
        AttendanceSession session = attendanceRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance session not found"));
        SecurityUtils.assertInstitutionAccess(session.getInstitutionId());
        SecurityUtils.assertBranchOrAdminAccess(session.getBranchId());

        AttendanceCorrection corr = new AttendanceCorrection();
        corr.setAttendanceSessionId(session.getId());
        corr.setCorrectedBy(operator.getUserId());
        corr.setPreviousCheckIn(session.getCheckInAt());
        corr.setPreviousCheckOut(session.getCheckOutAt());
        corr.setNewCheckIn(req.newCheckInAt());
        corr.setNewCheckOut(req.newCheckOutAt());
        corr.setReason(req.reason());
        correctionRepository.save(corr);

        session.setCheckInAt(req.newCheckInAt());
        session.setCheckOutAt(req.newCheckOutAt());
        if (req.newCheckOutAt() != null) {
            session.setDurationMinutes((int) Math.max(1, ChronoUnit.MINUTES.between(req.newCheckInAt(), req.newCheckOutAt())));
            session.setStatus("CHECKED_OUT");
        }
        AttendanceSession saved = attendanceRepository.save(session);
        auditService.log("ATTENDANCE_CORRECTED", "AttendanceSession", sessionId.toString(), Map.of("reason", req.reason()));
        return saved;
    }
}
