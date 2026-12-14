package com.libraryos.seating.service;

import com.libraryos.circulation.domain.Holiday;
import com.libraryos.circulation.repository.HolidayRepository;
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
import com.libraryos.shared.util.MoneyUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
public class SeatAllocationEngine {

    private static final int RECURRENCE_HORIZON_DAYS = 90;

    private final SeatRepository seatRepository;
    private final MemberRepository memberRepository;
    private final ShiftDefinitionRepository shiftRepository;
    private final ShiftOccurrenceRepository shiftOccurrenceRepository;
    private final HolidayRepository holidayRepository;
    private final SeatAllocationRepository allocationRepository;
    private final SeatBookingOccurrenceRepository occurrenceRepository;
    private final SeatReservationRepository reservationRepository;
    private final SeatMembershipRepository seatMembershipRepository;
    private final SeatTransferHistoryRepository transferHistoryRepository;
    private final AuditService auditService;
    private final OutboxPort outboxPort;
    private final SeatingRealtimePublisher realtimePublisher;

    public SeatAllocationEngine(
            SeatRepository seatRepository,
            MemberRepository memberRepository,
            ShiftDefinitionRepository shiftRepository,
            ShiftOccurrenceRepository shiftOccurrenceRepository,
            HolidayRepository holidayRepository,
            SeatAllocationRepository allocationRepository,
            SeatBookingOccurrenceRepository occurrenceRepository,
            SeatReservationRepository reservationRepository,
            SeatMembershipRepository seatMembershipRepository,
            SeatTransferHistoryRepository transferHistoryRepository,
            AuditService auditService,
            OutboxPort outboxPort,
            SeatingRealtimePublisher realtimePublisher
    ) {
        this.seatRepository = seatRepository;
        this.memberRepository = memberRepository;
        this.shiftRepository = shiftRepository;
        this.shiftOccurrenceRepository = shiftOccurrenceRepository;
        this.holidayRepository = holidayRepository;
        this.allocationRepository = allocationRepository;
        this.occurrenceRepository = occurrenceRepository;
        this.reservationRepository = reservationRepository;
        this.seatMembershipRepository = seatMembershipRepository;
        this.transferHistoryRepository = transferHistoryRepository;
        this.auditService = auditService;
        this.outboxPort = outboxPort;
        this.realtimePublisher = realtimePublisher;
    }

    @Transactional
    public SeatAllocation assignSeat(UUID seatId, AssignSeatRequest req) {
        if (!req.endAt().isAfter(req.startAt())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_INTERVAL", "End time must be after start time");
        }
        Seat seat = seatRepository.findByIdForUpdate(seatId)
                .orElseThrow(() -> new ResourceNotFoundException("Seat not found"));
        SecurityUtils.assertInstitutionAccess(seat.getInstitutionId());
        SecurityUtils.assertBranchOrAdminAccess(seat.getBranchId());

        if (!seat.isActive() || !"GOOD".equals(seat.getPhysicalCondition())) {
            throw new ConflictException("SEAT_UNAVAILABLE", "Seat " + seat.getSeatNumber() + " is under maintenance or closed");
        }

        Member member = memberRepository.findById(req.memberId())
                .orElseThrow(() -> new ResourceNotFoundException("Member not found"));
        SecurityUtils.assertInstitutionAccess(member.getInstitutionId());
        if (!"ACTIVE".equals(member.getStatus())) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "MEMBER_NOT_ACTIVE", "Member account is not ACTIVE");
        }

        ShiftDefinition shift = req.shiftId() != null
                ? shiftRepository.findById(req.shiftId()).orElseThrow(() -> new ResourceNotFoundException("Shift not found"))
                : null;

        ZoneId zoneId = ZoneId.of("Asia/Kolkata");
        List<OccurrenceWindow> windows = buildOccurrenceWindows(seat, shift, req.startAt(), req.endAt(), zoneId);
        if (windows.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "NO_BOOKABLE_DATES", "Selected range contains only closed days/holidays");
        }

        // Validate against reservations and existing booking occurrences
        for (OccurrenceWindow w : windows) {
            List<SeatBookingOccurrence> conflicts = occurrenceRepository.findOverlappingOccurrences(seatId, w.start(), w.end());
            if (!conflicts.isEmpty()) {
                throw new ConflictException("SEAT_CONFLICT", "Seat " + seat.getSeatNumber() + " already booked during requested shift/window");
            }
            List<SeatReservation> resConflicts = reservationRepository.findConflictingReservations(seatId, w.start(), w.end())
                    .stream().filter(r -> !r.getMemberId().equals(req.memberId())).toList();
            if (!resConflicts.isEmpty()) {
                throw new ConflictException("RESERVATION_CONFLICT", "Seat " + seat.getSeatNumber() + " has a conflicting reservation");
            }
        }

        SeatAllocation alloc = new SeatAllocation();
        alloc.setInstitutionId(seat.getInstitutionId());
        alloc.setBranchId(seat.getBranchId());
        alloc.setSeatId(seatId);
        alloc.setMemberId(member.getId());
        alloc.setSeatMembershipId(req.seatMembershipId());
        alloc.setShiftId(req.shiftId());
        alloc.setAllocationType(req.allocationType());
        alloc.setStartAt(req.startAt());
        alloc.setEndAt(req.endAt());
        alloc.setStatus("ACTIVE");
        alloc.setCreatedBy(SecurityUtils.requirePrincipal().getUserId());
        SeatAllocation saved = allocationRepository.save(alloc);

        try {
            List<SeatBookingOccurrence> rows = new ArrayList<>(windows.size());
            for (OccurrenceWindow w : windows) {
                SeatBookingOccurrence occ = new SeatBookingOccurrence();
                occ.setInstitutionId(seat.getInstitutionId());
                occ.setSeatId(seatId);
                occ.setAllocationId(saved.getId());
                occ.setMemberId(member.getId());
                occ.setShiftId(req.shiftId());
                occ.setOccurrenceDate(w.date());
                occ.setStartAt(w.start());
                occ.setEndAt(w.end());
                occ.setStatus("BOOKED");
                rows.add(occ);
            }
            occurrenceRepository.saveAll(rows);
            occurrenceRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("SEAT_CONFLICT", "Concurrent booking detected for seat " + seat.getSeatNumber());
        }

        auditService.log("SEAT_ASSIGNED", "SeatAllocation", saved.getId().toString(),
                Map.of("seatId", seatId.toString(), "memberId", member.getId().toString()));
        outboxPort.publish(seat.getInstitutionId(), "SeatAllocation", saved.getId().toString(),
                "SEAT_ASSIGNED", "seat-assign-" + saved.getId(),
                Map.of("seatNumber", seat.getSeatNumber(), "memberId", member.getId().toString()));
        realtimePublisher.publishBranchEvent(seat.getBranchId(), "SEAT_ASSIGNED", seatId, seat.getReadingRoomId(), "ASSIGNED");
        return saved;
    }

    @Transactional
    public void releaseSeat(UUID seatId, String reason) {
        Seat seat = seatRepository.findByIdForUpdate(seatId)
                .orElseThrow(() -> new ResourceNotFoundException("Seat not found"));
        SecurityUtils.assertInstitutionAccess(seat.getInstitutionId());
        SecurityUtils.assertBranchOrAdminAccess(seat.getBranchId());

        List<SeatAllocation> active = allocationRepository.findBySeatIdAndStatus(seatId, "ACTIVE");
        for (SeatAllocation a : active) {
            a.setStatus("RELEASED");
            a.setReleasedAt(Instant.now());
            allocationRepository.save(a);
            occurrenceRepository.cancelByAllocationId(a.getId());
            if (a.getSeatMembershipId() != null) {
                seatMembershipRepository.findById(a.getSeatMembershipId()).ifPresent(m -> {
                    m.setSeatId(null);
                    m.setUpdatedAt(Instant.now());
                    seatMembershipRepository.save(m);
                });
            }
        }

        auditService.log("SEAT_RELEASED", "Seat", seatId.toString(),
                Map.of("seatNumber", seat.getSeatNumber(), "reason", reason != null ? reason : "Manager release"));
        realtimePublisher.publishBranchEvent(seat.getBranchId(), "SEAT_RELEASED", seatId, seat.getReadingRoomId(), "AVAILABLE");
    }

    @Transactional
    public SeatTransferHistory transferSeat(TransferSeatRequest req) {
        SeatMembership membership = seatMembershipRepository.findByIdForUpdate(req.seatMembershipId())
                .orElseThrow(() -> new ResourceNotFoundException("Seat membership not found"));
        SecurityUtils.assertInstitutionAccess(membership.getInstitutionId());
        SecurityUtils.assertBranchOrAdminAccess(membership.getBranchId());

        if (!"ACTIVE".equals(membership.getStatus()) && !"EXPIRING_SOON".equals(membership.getStatus())) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "MEMBERSHIP_INACTIVE", "Only active memberships can transfer seats");
        }
        if (membership.getSeatId() == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "NO_CURRENT_SEAT", "Membership does not currently have a seat assigned");
        }
        UUID fromSeatId = membership.getSeatId();
        UUID toSeatId = req.toSeatId();
        if (fromSeatId.equals(toSeatId)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "SAME_SEAT", "Source and destination seats must differ");
        }

        // Deterministic lock order prevents deadlocks during simultaneous transfers
        UUID firstLock = fromSeatId.compareTo(toSeatId) < 0 ? fromSeatId : toSeatId;
        UUID secondLock = fromSeatId.compareTo(toSeatId) < 0 ? toSeatId : fromSeatId;
        seatRepository.findByIdForUpdate(firstLock).orElseThrow(() -> new ResourceNotFoundException("Seat not found"));
        seatRepository.findByIdForUpdate(secondLock).orElseThrow(() -> new ResourceNotFoundException("Seat not found"));

        Seat fromSeat = seatRepository.findById(fromSeatId).orElseThrow();
        Seat toSeat = seatRepository.findById(toSeatId).orElseThrow();
        if (!toSeat.getBranchId().equals(membership.getBranchId())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "CROSS_BRANCH_TRANSFER", "Cannot transfer to a seat in another branch");
        }
        if (!toSeat.isActive() || !"GOOD".equals(toSeat.getPhysicalCondition())) {
            throw new ConflictException("DEST_SEAT_UNAVAILABLE", "Destination seat is under maintenance or closed");
        }

        // Close old allocations & cancel old future occurrences
        Instant now = Instant.now();
        Instant allocStart = now.isAfter(membership.getStartAt()) ? now : membership.getStartAt();
        List<SeatAllocation> oldAllocs = allocationRepository.findBySeatMembershipIdAndStatus(membership.getId(), "ACTIVE");
        for (SeatAllocation oa : oldAllocs) {
            oa.setStatus("RELEASED");
            oa.setReleasedAt(now);
            allocationRepository.save(oa);
            occurrenceRepository.cancelByAllocationId(oa.getId());
        }

        // Reallocate on destination preserving membership duration and shift
        if (membership.getEndAt().isAfter(allocStart)) {
            assignSeat(toSeatId, new AssignSeatRequest(
                    membership.getMemberId(),
                    membership.getId(),
                    membership.getShiftId(),
                    "TRANSFER",
                    allocStart,
                    membership.getEndAt()
            ));
        }

        membership.setSeatId(toSeatId);
        membership.setUpdatedAt(now);
        seatMembershipRepository.save(membership);

        SeatTransferHistory history = new SeatTransferHistory();
        history.setInstitutionId(membership.getInstitutionId());
        history.setMemberId(membership.getMemberId());
        history.setSeatMembershipId(membership.getId());
        history.setFromSeatId(fromSeatId);
        history.setToSeatId(toSeatId);
        history.setTransferType("TRANSFER");
        history.setFeeAdjustment(MoneyUtils.scale(req.feeAdjustment()));
        history.setReason(req.reason());
        history.setPerformedBy(SecurityUtils.requirePrincipal().getUserId());
        SeatTransferHistory saved = transferHistoryRepository.save(history);

        auditService.log("SEAT_TRANSFERRED", "SeatMembership", membership.getId().toString(),
                Map.of("fromSeat", fromSeat.getSeatNumber(), "toSeat", toSeat.getSeatNumber()));
        realtimePublisher.publishBranchEvent(membership.getBranchId(), "SEAT_RELEASED", fromSeatId, fromSeat.getReadingRoomId(), "AVAILABLE");
        realtimePublisher.publishBranchEvent(membership.getBranchId(), "SEAT_TRANSFERRED", toSeatId, toSeat.getReadingRoomId(), "ASSIGNED");
        return saved;
    }

    @Transactional
    public List<SeatTransferHistory> swapSeats(SwapSeatsRequest req) {
        if (req.firstMembershipId().equals(req.secondMembershipId())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "SAME_MEMBERSHIP", "Cannot swap a membership with itself");
        }
        UUID m1Lock = req.firstMembershipId().compareTo(req.secondMembershipId()) < 0 ? req.firstMembershipId() : req.secondMembershipId();
        UUID m2Lock = req.firstMembershipId().compareTo(req.secondMembershipId()) < 0 ? req.secondMembershipId() : req.firstMembershipId();

        seatMembershipRepository.findByIdForUpdate(m1Lock).orElseThrow(() -> new ResourceNotFoundException("Membership not found"));
        seatMembershipRepository.findByIdForUpdate(m2Lock).orElseThrow(() -> new ResourceNotFoundException("Membership not found"));

        SeatMembership m1 = seatMembershipRepository.findById(req.firstMembershipId()).orElseThrow();
        SeatMembership m2 = seatMembershipRepository.findById(req.secondMembershipId()).orElseThrow();
        SecurityUtils.assertInstitutionAccess(m1.getInstitutionId());
        SecurityUtils.assertBranchOrAdminAccess(m1.getBranchId());
        if (!m1.getBranchId().equals(m2.getBranchId())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "CROSS_BRANCH_SWAP", "Memberships must belong to the same branch");
        }
        if (m1.getSeatId() == null || m2.getSeatId() == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "SEAT_REQUIRED", "Both memberships must have assigned seats to swap");
        }

        UUID seat1Id = m1.getSeatId();
        UUID seat2Id = m2.getSeatId();
        UUID s1Lock = seat1Id.compareTo(seat2Id) < 0 ? seat1Id : seat2Id;
        UUID s2Lock = seat1Id.compareTo(seat2Id) < 0 ? seat2Id : seat1Id;
        Seat lockA = seatRepository.findByIdForUpdate(s1Lock).orElseThrow();
        Seat lockB = seatRepository.findByIdForUpdate(s2Lock).orElseThrow();

        Seat seat1 = lockA.getId().equals(seat1Id) ? lockA : lockB;
        Seat seat2 = lockA.getId().equals(seat2Id) ? lockA : lockB;

        Instant now = Instant.now();
        // Release both old allocations atomically
        for (SeatMembership m : List.of(m1, m2)) {
            for (SeatAllocation oa : allocationRepository.findBySeatMembershipIdAndStatus(m.getId(), "ACTIVE")) {
                oa.setStatus("RELEASED");
                oa.setReleasedAt(now);
                allocationRepository.save(oa);
                occurrenceRepository.cancelByAllocationId(oa.getId());
            }
        }
        occurrenceRepository.flush();

        // Assign each to the other's seat
        Instant m1Start = now.isAfter(m1.getStartAt()) ? now : m1.getStartAt();
        Instant m2Start = now.isAfter(m2.getStartAt()) ? now : m2.getStartAt();
        assignSeat(seat2Id, new AssignSeatRequest(m1.getMemberId(), m1.getId(), m1.getShiftId(), "SWAP", m1Start, m1.getEndAt()));
        assignSeat(seat1Id, new AssignSeatRequest(m2.getMemberId(), m2.getId(), m2.getShiftId(), "SWAP", m2Start, m2.getEndAt()));

        m1.setSeatId(seat2Id);
        m1.setUpdatedAt(now);
        m2.setSeatId(seat1Id);
        m2.setUpdatedAt(now);
        seatMembershipRepository.save(m1);
        seatMembershipRepository.save(m2);

        SeatTransferHistory h1 = new SeatTransferHistory();
        h1.setInstitutionId(m1.getInstitutionId());
        h1.setMemberId(m1.getMemberId());
        h1.setSeatMembershipId(m1.getId());
        h1.setFromSeatId(seat1Id);
        h1.setToSeatId(seat2Id);
        h1.setTransferType("SWAP");
        h1.setReason(req.reason());
        h1.setPerformedBy(SecurityUtils.requirePrincipal().getUserId());

        SeatTransferHistory h2 = new SeatTransferHistory();
        h2.setInstitutionId(m2.getInstitutionId());
        h2.setMemberId(m2.getMemberId());
        h2.setSeatMembershipId(m2.getId());
        h2.setFromSeatId(seat2Id);
        h2.setToSeatId(seat1Id);
        h2.setTransferType("SWAP");
        h2.setReason(req.reason());
        h2.setPerformedBy(SecurityUtils.requirePrincipal().getUserId());

        List<SeatTransferHistory> saved = List.of(transferHistoryRepository.save(h1), transferHistoryRepository.save(h2));
        auditService.log("SEATS_SWAPPED", "SeatSwap", seat1Id + "<->" + seat2Id,
                Map.of("m1", m1.getId().toString(), "m2", m2.getId().toString()));
        realtimePublisher.publishBranchEvent(m1.getBranchId(), "SEAT_SWAPPED", seat1Id, seat1.getReadingRoomId(), "ASSIGNED");
        realtimePublisher.publishBranchEvent(m2.getBranchId(), "SEAT_SWAPPED", seat2Id, seat2.getReadingRoomId(), "ASSIGNED");
        return saved;
    }

    public List<Seat> findAvailableSeats(UUID branchId, UUID readingRoomId, Instant startAt, Instant endAt) {
        List<Seat> candidates = readingRoomId != null
                ? seatRepository.findByReadingRoomIdAndIsActiveTrueOrderBySeatNumberAsc(readingRoomId)
                : seatRepository.findByBranchIdAndIsActiveTrueOrderBySeatNumberAsc(branchId);
        return candidates.stream()
                .filter(s -> "GOOD".equals(s.getPhysicalCondition()))
                .filter(s -> occurrenceRepository.findOverlappingOccurrences(s.getId(), startAt, endAt).isEmpty())
                .filter(s -> reservationRepository.findConflictingReservations(s.getId(), startAt, endAt).isEmpty())
                .toList();
    }

    public List<OccurrenceWindow> buildOccurrenceWindows(Seat seat, ShiftDefinition shift,
                                                         Instant startAt, Instant endAt, ZoneId zoneId) {
        Set<LocalDate> holidayDates = new HashSet<>();
        for (Holiday h : holidayRepository.findApplicableHolidays(seat.getInstitutionId(), seat.getBranchId())) {
            holidayDates.add(h.getHolidayDate());
        }

        List<OccurrenceWindow> windows = new ArrayList<>();
        if (shift == null || shift.isFullDay()) {
            // Contiguous window for hourly/walk-in/full-day memberships
            LocalDate startDate = startAt.atZone(zoneId).toLocalDate();
            windows.add(new OccurrenceWindow(startDate, startAt, endAt));
            return windows;
        }

        LocalDate firstDate = startAt.atZone(zoneId).toLocalDate();
        LocalDate endDate = endAt.atZone(zoneId).toLocalDate();
        LocalDate maxHorizon = firstDate.plusDays(RECURRENCE_HORIZON_DAYS);
        LocalDate limitDate = endDate.isAfter(maxHorizon) ? maxHorizon : endDate;

        for (LocalDate d = firstDate; !d.isAfter(limitDate); d = d.plusDays(1)) {
            final LocalDate day = d;
            if (holidayDates.contains(day)) {
                continue;
            }
            Optional<ShiftOccurrence> override = shiftOccurrenceRepository.findByShiftIdAndOccurrenceDate(shift.getId(), day);
            if (override.isPresent() && override.get().isClosed()) {
                continue;
            }
            Instant occStart = override.map(ShiftOccurrence::getStartAt)
                    .orElseGet(() -> ZonedDateTime.of(day, shift.getStartTime(), zoneId).toInstant());
            Instant occEnd = override.map(ShiftOccurrence::getEndAt)
                    .orElseGet(() -> {
                        LocalDate nextDay = (shift.isCrossesMidnight() || !shift.getEndTime().isAfter(shift.getStartTime()))
                                ? day.plusDays(1)
                                : day;
                        return ZonedDateTime.of(nextDay, shift.getEndTime(), zoneId).toInstant();
                    });
            if (occEnd.isAfter(startAt) && occStart.isBefore(endAt)) {
                Instant clampedStart = occStart.isBefore(startAt) ? startAt : occStart;
                Instant clampedEnd = occEnd.isAfter(endAt) ? endAt : occEnd;
                if (clampedEnd.isAfter(clampedStart)) {
                    windows.add(new OccurrenceWindow(day, clampedStart, clampedEnd));
                }
            }
        }
        return windows;
    }

    public record OccurrenceWindow(LocalDate date, Instant start, Instant end) {}
}
