package com.libraryos.seating.service;

import com.libraryos.finance.repository.PaymentRepository;
import com.libraryos.seating.domain.*;
import com.libraryos.seating.repository.*;
import com.libraryos.shared.security.SecurityUtils;
import com.libraryos.shared.security.UserPrincipal;
import com.libraryos.shared.util.MoneyUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class SeatingAnalyticsService {

    private final SeatRepository seatRepository;
    private final SeatAllocationRepository allocationRepository;
    private final SeatReservationRepository reservationRepository;
    private final SeatMembershipRepository seatMembershipRepository;
    private final AttendanceSessionRepository attendanceRepository;
    private final MembershipInvoiceRepository invoiceRepository;
    private final MembershipPlanRepository planRepository;
    private final ShiftDefinitionRepository shiftRepository;
    private final PaymentRepository paymentRepository;

    public SeatingAnalyticsService(
            SeatRepository seatRepository,
            SeatAllocationRepository allocationRepository,
            SeatReservationRepository reservationRepository,
            SeatMembershipRepository seatMembershipRepository,
            AttendanceSessionRepository attendanceRepository,
            MembershipInvoiceRepository invoiceRepository,
            MembershipPlanRepository planRepository,
            ShiftDefinitionRepository shiftRepository,
            PaymentRepository paymentRepository
    ) {
        this.seatRepository = seatRepository;
        this.allocationRepository = allocationRepository;
        this.reservationRepository = reservationRepository;
        this.seatMembershipRepository = seatMembershipRepository;
        this.attendanceRepository = attendanceRepository;
        this.invoiceRepository = invoiceRepository;
        this.planRepository = planRepository;
        this.shiftRepository = shiftRepository;
        this.paymentRepository = paymentRepository;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getOccupancyAnalytics(UUID branchId) {
        UserPrincipal p = SecurityUtils.requirePrincipal();
        UUID instId = p.getInstitutionId();

        List<Seat> seats = branchId != null
                ? seatRepository.findByBranchIdAndIsActiveTrueOrderBySeatNumberAsc(branchId)
                : seatRepository.findByInstitutionIdAndIsActiveTrue(instId);

        long totalSeats = seats.size();
        long maintenanceSeats = seats.stream().filter(s -> !"GOOD".equals(s.getPhysicalCondition())).count();

        Set<UUID> assignedSeatIds = new HashSet<>();
        Instant now = Instant.now();
        for (Seat s : seats) {
            if (!allocationRepository.findOverlappingActive(s.getId(), now, now.plusSeconds(60)).isEmpty()) {
                assignedSeatIds.add(s.getId());
            }
        }

        long reservedSeats = seats.stream()
                .filter(s -> !assignedSeatIds.contains(s.getId()))
                .filter(s -> !reservationRepository.findConflictingReservations(s.getId(), now, now.plusSeconds(60)).isEmpty())
                .count();

        long occupiedSeats = branchId != null
                ? attendanceRepository.countByBranchIdAndStatus(branchId, "ACTIVE")
                : seatMembershipRepository.findByInstitutionIdOrderByCreatedAtDesc(instId).stream()
                .filter(m -> "ACTIVE".equals(m.getStatus())).count();
        if (branchId == null) {
            // Count actual active attendance sessions across institution
            occupiedSeats = attendanceRepository.findAll().stream()
                    .filter(a -> instId.equals(a.getInstitutionId()) && "ACTIVE".equals(a.getStatus()))
                    .count();
        }

        long availableSeats = Math.max(0, totalSeats - maintenanceSeats - assignedSeatIds.size() - reservedSeats);

        // Occupancy by shift breakdown
        List<Map<String, Object>> byShift = new ArrayList<>();
        List<SeatMembership> activeMemberships = branchId != null
                ? seatMembershipRepository.findByBranchIdAndStatusInOrderByEndAtAsc(branchId, List.of("ACTIVE", "EXPIRING_SOON"))
                : seatMembershipRepository.findByInstitutionIdOrderByCreatedAtDesc(instId).stream()
                .filter(m -> "ACTIVE".equals(m.getStatus()) || "EXPIRING_SOON".equals(m.getStatus())).toList();

        Map<UUID, ShiftDefinition> shiftsById = new HashMap<>();
        shiftRepository.findByInstitutionIdAndIsActiveTrueOrderByStartTimeAsc(instId)
                .forEach(sh -> shiftsById.put(sh.getId(), sh));
        Map<String, Long> shiftCounts = new LinkedHashMap<>();
        for (SeatMembership m : activeMemberships) {
            String shiftName = m.getShiftId() != null && shiftsById.containsKey(m.getShiftId())
                    ? shiftsById.get(m.getShiftId()).getName()
                    : "Flexible / All-Day";
            shiftCounts.merge(shiftName, 1L, Long::sum);
        }
        shiftCounts.forEach((k, v) -> byShift.add(Map.of("shiftName", k, "activeMembers", v)));

        // Average attendance duration over last 30 days
        Instant thirtyDaysAgo = now.minus(30, ChronoUnit.DAYS);
        List<AttendanceSession> recentSessions = branchId != null
                ? attendanceRepository.findByBranchIdAndCheckInAtBetweenOrderByCheckInAtDesc(branchId, thirtyDaysAgo, now)
                : attendanceRepository.findAll().stream()
                .filter(a -> instId.equals(a.getInstitutionId()) && a.getCheckInAt().isAfter(thirtyDaysAgo)).toList();

        double avgMinutes = recentSessions.stream()
                .filter(a -> a.getDurationMinutes() != null)
                .mapToInt(AttendanceSession::getDurationMinutes)
                .average()
                .orElse(0.0);

        Map<Integer, Long> hourlyCheckins = new TreeMap<>();
        for (AttendanceSession a : recentSessions) {
            int hour = a.getCheckInAt().atZone(ZoneOffset.ofHoursMinutes(5, 30)).getHour();
            hourlyCheckins.merge(hour, 1L, Long::sum);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalSeats", totalSeats);
        out.put("availableSeats", availableSeats);
        out.put("assignedSeats", assignedSeatIds.size());
        out.put("physicallyOccupiedSeats", occupiedSeats);
        out.put("reservedSeats", reservedSeats);
        out.put("maintenanceSeats", maintenanceSeats);
        out.put("occupancyRatePercent", totalSeats == 0 ? 0.0
                : BigDecimal.valueOf(assignedSeatIds.size() * 100.0 / totalSeats).setScale(1, RoundingMode.HALF_UP).doubleValue());
        out.put("averageAttendanceMinutes", Math.round(avgMinutes));
        out.put("byShift", byShift);
        out.put("hourlyCheckins", hourlyCheckins.entrySet().stream()
                .map(e -> Map.of("hour", String.format("%02d:00", e.getKey()), "checkIns", e.getValue()))
                .toList());
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getMembershipRevenueAnalytics(UUID branchId) {
        UserPrincipal p = SecurityUtils.requirePrincipal();
        UUID instId = p.getInstitutionId();

        List<MembershipInvoice> invoices = branchId != null
                ? invoiceRepository.findByBranchIdOrderByCreatedAtDesc(branchId)
                : invoiceRepository.findAll().stream().filter(i -> instId.equals(i.getInstitutionId())).toList();

        BigDecimal invoicedRevenue = MoneyUtils.zero();
        BigDecimal actualRevenue = MoneyUtils.zero();
        BigDecimal outstandingFees = MoneyUtils.zero();
        BigDecimal overdueFees = MoneyUtils.zero();
        Instant now = Instant.now();

        for (MembershipInvoice inv : invoices) {
            if (!"CANCELLED".equals(inv.getStatus())) {
                invoicedRevenue = invoicedRevenue.add(inv.getTotalAmount());
            }
            actualRevenue = actualRevenue.add(inv.getPaidAmount());
            BigDecimal due = inv.getOutstanding();
            if (due.compareTo(BigDecimal.ZERO) > 0) {
                outstandingFees = outstandingFees.add(due);
                if (inv.getDueAt().isBefore(now)) {
                    overdueFees = overdueFees.add(due);
                }
            }
        }

        List<SeatMembership> allMemberships = branchId != null
                ? seatMembershipRepository.findByBranchIdAndStatusInOrderByEndAtAsc(branchId,
                List.of("ACTIVE", "EXPIRING_SOON", "EXPIRED", "FROZEN", "CANCELLED"))
                : seatMembershipRepository.findByInstitutionIdOrderByCreatedAtDesc(instId);

        long activeCount = allMemberships.stream().filter(m -> "ACTIVE".equals(m.getStatus()) || "EXPIRING_SOON".equals(m.getStatus())).count();
        long expiringSoonCount = allMemberships.stream().filter(m -> "EXPIRING_SOON".equals(m.getStatus())
                || ("ACTIVE".equals(m.getStatus()) && m.getEndAt().isBefore(now.plus(7, ChronoUnit.DAYS)))).count();
        long cancelledCount = allMemberships.stream().filter(m -> "CANCELLED".equals(m.getStatus())).count();

        // Forecast next 30 days from active memberships expiring within 30 days
        BigDecimal forecastRevenue30d = allMemberships.stream()
                .filter(m -> ("ACTIVE".equals(m.getStatus()) || "EXPIRING_SOON".equals(m.getStatus()))
                        && m.getEndAt().isAfter(now) && m.getEndAt().isBefore(now.plus(30, ChronoUnit.DAYS)))
                .map(SeatMembership::getAgreedBaseFee)
                .reduce(MoneyUtils.zero(), BigDecimal::add);

        // Revenue by plan breakdown
        Map<UUID, MembershipPlan> plans = new HashMap<>();
        planRepository.findByInstitutionIdAndIsActiveTrueOrderByBaseFeeAsc(instId).forEach(pl -> plans.put(pl.getId(), pl));
        Map<String, BigDecimal> revByPlan = new LinkedHashMap<>();
        for (SeatMembership m : allMemberships) {
            String planName = plans.containsKey(m.getPlanId()) ? plans.get(m.getPlanId()).getName() : "Study Plan";
            revByPlan.merge(planName, m.getAgreedTotalFee(), BigDecimal::add);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("actualCollectedRevenue", MoneyUtils.scale(actualRevenue));
        out.put("invoicedRevenue", MoneyUtils.scale(invoicedRevenue));
        out.put("forecastRevenue30Days", MoneyUtils.scale(forecastRevenue30d));
        out.put("outstandingFees", MoneyUtils.scale(outstandingFees));
        out.put("overdueFees", MoneyUtils.scale(overdueFees));
        out.put("activeStudyMemberships", activeCount);
        out.put("expiringSoonMemberships", expiringSoonCount);
        out.put("cancelledMemberships", cancelledCount);
        out.put("revenueByPlan", revByPlan.entrySet().stream()
                .map(e -> Map.of("plan", e.getKey(), "amount", MoneyUtils.scale(e.getValue())))
                .toList());
        out.put("totalLibraryPaymentsCollected", paymentRepository.sumCollectedByInstitution(instId));
        return out;
    }
}
