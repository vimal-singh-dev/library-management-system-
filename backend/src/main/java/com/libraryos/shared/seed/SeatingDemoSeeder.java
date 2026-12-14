package com.libraryos.shared.seed;

import com.libraryos.iam.domain.Branch;
import com.libraryos.iam.domain.Institution;
import com.libraryos.iam.domain.User;
import com.libraryos.iam.repository.BranchRepository;
import com.libraryos.iam.repository.InstitutionRepository;
import com.libraryos.iam.repository.UserRepository;
import com.libraryos.membership.domain.Member;
import com.libraryos.membership.repository.MemberRepository;
import com.libraryos.seating.domain.*;
import com.libraryos.seating.repository.*;
import com.libraryos.shared.util.MoneyUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Component
@Order(2)
@ConditionalOnProperty(name = "libraryos.features.seed-demo-data", havingValue = "true")
public class SeatingDemoSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeatingDemoSeeder.class);

    private final InstitutionRepository institutionRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final MemberRepository memberRepository;
    private final BuildingRepository buildingRepository;
    private final FloorRepository floorRepository;
    private final ReadingRoomRepository roomRepository;
    private final SeatingZoneRepository zoneRepository;
    private final FloorPlanRepository floorPlanRepository;
    private final FloorPlanVersionRepository versionRepository;
    private final FloorPlanObjectRepository objectRepository;
    private final SeatTypeRepository seatTypeRepository;
    private final SeatRepository seatRepository;
    private final ShiftDefinitionRepository shiftRepository;
    private final MembershipPlanRepository planRepository;
    private final PricingRuleRepository pricingRuleRepository;
    private final SeatMembershipRepository seatMembershipRepository;
    private final SeatAllocationRepository allocationRepository;
    private final SeatBookingOccurrenceRepository occurrenceRepository;
    private final MembershipInvoiceRepository invoiceRepository;
    private final MembershipInvoiceItemRepository invoiceItemRepository;
    private final MembershipCardRepository cardRepository;
    private final AttendanceSessionRepository attendanceRepository;
    private final ReminderScheduleRepository reminderScheduleRepository;

    public SeatingDemoSeeder(
            InstitutionRepository institutionRepository,
            BranchRepository branchRepository,
            UserRepository userRepository,
            MemberRepository memberRepository,
            BuildingRepository buildingRepository,
            FloorRepository floorRepository,
            ReadingRoomRepository roomRepository,
            SeatingZoneRepository zoneRepository,
            FloorPlanRepository floorPlanRepository,
            FloorPlanVersionRepository versionRepository,
            FloorPlanObjectRepository objectRepository,
            SeatTypeRepository seatTypeRepository,
            SeatRepository seatRepository,
            ShiftDefinitionRepository shiftRepository,
            MembershipPlanRepository planRepository,
            PricingRuleRepository pricingRuleRepository,
            SeatMembershipRepository seatMembershipRepository,
            SeatAllocationRepository allocationRepository,
            SeatBookingOccurrenceRepository occurrenceRepository,
            MembershipInvoiceRepository invoiceRepository,
            MembershipInvoiceItemRepository invoiceItemRepository,
            MembershipCardRepository cardRepository,
            AttendanceSessionRepository attendanceRepository,
            ReminderScheduleRepository reminderScheduleRepository
    ) {
        this.institutionRepository = institutionRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.memberRepository = memberRepository;
        this.buildingRepository = buildingRepository;
        this.floorRepository = floorRepository;
        this.roomRepository = roomRepository;
        this.zoneRepository = zoneRepository;
        this.floorPlanRepository = floorPlanRepository;
        this.versionRepository = versionRepository;
        this.objectRepository = objectRepository;
        this.seatTypeRepository = seatTypeRepository;
        this.seatRepository = seatRepository;
        this.shiftRepository = shiftRepository;
        this.planRepository = planRepository;
        this.pricingRuleRepository = pricingRuleRepository;
        this.seatMembershipRepository = seatMembershipRepository;
        this.allocationRepository = allocationRepository;
        this.occurrenceRepository = occurrenceRepository;
        this.invoiceRepository = invoiceRepository;
        this.invoiceItemRepository = invoiceItemRepository;
        this.cardRepository = cardRepository;
        this.attendanceRepository = attendanceRepository;
        this.reminderScheduleRepository = reminderScheduleRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Institution inst = institutionRepository.findByCode("NIES").orElse(null);
        if (inst == null) return;
        Branch mainBranch = branchRepository.findByInstitutionIdAndCode(inst.getId(), "MAIN").orElse(null);
        if (mainBranch == null) return;
        if (!buildingRepository.findByBranchIdAndIsActiveTrueOrderByNameAsc(mainBranch.getId()).isEmpty()) {
            return;
        }

        log.info("Seeding LibraryOS Section 35 visual study-space & floor-plan demo data...");

        Building bldg = new Building();
        bldg.setInstitutionId(inst.getId());
        bldg.setBranchId(mainBranch.getId());
        bldg.setCode("NSB");
        bldg.setName("North Study Complex");
        bldg.setAddress("Main Campus Central Wing");
        bldg = buildingRepository.save(bldg);

        Floor floor1 = new Floor();
        floor1.setBuildingId(bldg.getId());
        floor1.setFloorNumber(1);
        floor1.setName("First Floor — Quiet Study & Cabins");
        floor1 = floorRepository.save(floor1);

        ReadingRoom hallA = new ReadingRoom();
        hallA.setFloorId(floor1.getId());
        hallA.setCode("HALL-A");
        hallA.setName("Reading Hall A (AC Silent)");
        hallA.setRoomType("READING_HALL");
        hallA.setWidthPx(1200);
        hallA.setHeightPx(760);
        hallA.setGridSize(20);
        hallA = roomRepository.save(hallA);

        SeatingZone silentZone = createZone(hallA.getId(), "SILENT", "Silent AC Zone", "SILENT", "#3730A3");
        SeatingZone cabinZone = createZone(hallA.getId(), "CABINS", "Private Cabin Wing", "CABIN", "#0F766E");

        SeatType stdAc = createSeatType(inst.getId(), "STD_AC", "Standard AC Desk", "1200.00", true, false, true);
        SeatType cabinType = createSeatType(inst.getId(), "CABIN_VIP", "Private Study Cabin", "2400.00", true, true, true);

        ShiftDefinition morning = createShift(inst.getId(), mainBranch.getId(), "MORN", "Morning (06:00–12:00)", LocalTime.of(6, 0), LocalTime.of(12, 0), false, false);
        ShiftDefinition afternoon = createShift(inst.getId(), mainBranch.getId(), "AFT", "Afternoon (12:00–18:00)", LocalTime.of(12, 0), LocalTime.of(18, 0), false, false);
        ShiftDefinition evening = createShift(inst.getId(), mainBranch.getId(), "EVE", "Evening (18:00–00:00)", LocalTime.of(18, 0), LocalTime.MIDNIGHT, true, false);
        createShift(inst.getId(), mainBranch.getId(), "NIGHT", "Night Owl (00:00–06:00)", LocalTime.MIDNIGHT, LocalTime.of(6, 0), false, false);
        ShiftDefinition fullDay = createShift(inst.getId(), mainBranch.getId(), "FULL", "Full-Day Pass", LocalTime.of(6, 0), LocalTime.of(23, 59), false, true);

        MembershipPlan monthlyFull = createPlan(inst.getId(), "M-FULL-AC", "Monthly Full-Day AC Desk", "MONTHLY", 30, "FIXED", fullDay.getId(), stdAc.getId(), "1500.00", "200.00", "500.00", "18.00", 3, true);
        MembershipPlan monthlyMorn = createPlan(inst.getId(), "M-MORN-AC", "Monthly Morning Shift", "MONTHLY", 30, "FIXED", morning.getId(), stdAc.getId(), "900.00", "100.00", "300.00", "18.00", 3, false);
        createPlan(inst.getId(), "Q-CABIN", "Quarterly Private Cabin", "QUARTERLY", 90, "FIXED", fullDay.getId(), cabinType.getId(), "6500.00", "250.00", "1000.00", "18.00", 5, true);

        PricingRule studentPromo = new PricingRule();
        studentPromo.setInstitutionId(inst.getId());
        studentPromo.setCode("STUDENT10");
        studentPromo.setName("Student 10% Scholarship Discount");
        studentPromo.setRuleType("STUDENT_DISCOUNT");
        studentPromo.setDiscountPercent(new BigDecimal("10.00"));
        pricingRuleRepository.save(studentPromo);

        for (int offset : List.of(-7, -3, -1, 0, 1, 3, 7)) {
            ReminderSchedule rs = new ReminderSchedule();
            rs.setInstitutionId(inst.getId());
            rs.setOffsetDays(offset);
            rs.setChannel("EMAIL");
            reminderScheduleRepository.save(rs);
        }

        // Create floor plan & 24 seats + furniture infrastructure
        FloorPlan fp = new FloorPlan();
        fp.setInstitutionId(inst.getId());
        fp.setBranchId(mainBranch.getId());
        fp.setReadingRoomId(hallA.getId());
        fp.setName("Reading Hall A Layout");
        fp = floorPlanRepository.save(fp);

        List<Map<String, Object>> objects = new ArrayList<>();
        // Perimeter walls, reception, water dispenser, AC, door, bookshelf, exit
        objects.add(infraObj("wall-top", "WALL", "North Wall", 20, 20, 1140, 14));
        objects.add(infraObj("door-main", "DOOR", "Main Entry", 60, 20, 70, 18));
        objects.add(infraObj("recep-1", "RECEPTION", "Reception & QR Kiosk", 160, 50, 180, 56));
        objects.add(infraObj("water-1", "WATER_DISPENSER", "RO Water", 980, 50, 60, 50));
        objects.add(infraObj("exit-1", "EMERGENCY_EXIT", "Fire Exit", 1070, 50, 80, 40));
        objects.add(infraObj("shelf-1", "BOOKSHELF", "Reference Shelf", 60, 640, 260, 44));
        objects.add(infraObj("ac-1", "AC_UNIT", "Split AC 2T", 540, 38, 120, 24));
        objects.add(infraObj("locker-1", "LOCKER", "Lockers L01-L24", 360, 640, 220, 44));

        List<Seat> createdSeats = new ArrayList<>();
        // 3 rows x 6 columns of standard desks (A01..A18)
        int num = 1;
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 6; c++) {
                String code = String.format("A%02d", num++);
                double x = 80 + c * 110;
                double y = 160 + r * 110;
                Seat seat = createSeat(inst.getId(), mainBranch.getId(), hallA.getId(), silentZone.getId(), stdAc.getId(),
                        code, x, y, 76, 52, num == 2, true, r == 0);
                if ("A18".equals(code)) {
                    seat.setPhysicalCondition("MAINTENANCE");
                    seatRepository.save(seat);
                }
                createdSeats.add(seat);
                objects.add(seatObj("seat-" + code, seat.getId(), code, r == 0 && c == 0 ? "ACCESSIBLE_SEAT" : "SEAT",
                        seat.getZoneId(), seat.getSeatTypeId(), x, y, 76, 52));
            }
        }
        // 6 Private Cabins (C01..C06) on right wing
        for (int i = 0; i < 6; i++) {
            String code = String.format("C%02d", i + 1);
            int col = i % 2;
            int row = i / 2;
            double x = 810 + col * 140;
            double y = 160 + row * 120;
            Seat seat = createSeat(inst.getId(), mainBranch.getId(), hallA.getId(), cabinZone.getId(), cabinType.getId(),
                    code, x, y, 110, 84, false, true, true);
            createdSeats.add(seat);
            objects.add(seatObj("cabin-" + code, seat.getId(), code, "CABIN",
                    seat.getZoneId(), seat.getSeatTypeId(), x, y, 110, 84));
        }

        User librarian = userRepository.findByEmailIgnoreCase("librarian@libraryos.local").orElse(null);
        FloorPlanVersion ver = new FloorPlanVersion();
        ver.setFloorPlanId(fp.getId());
        ver.setVersionNumber(1);
        ver.setStatus("PUBLISHED");
        ver.setCanvasWidth(1200);
        ver.setCanvasHeight(760);
        ver.setGridSize(20);
        ver.setLayoutJson(objects);
        ver.setNotes("Initial published layout with 18 AC desks + 6 private cabins");
        ver.setCreatedBy(librarian != null ? librarian.getId() : null);
        ver.setPublishedBy(librarian != null ? librarian.getId() : null);
        ver.setPublishedAt(Instant.now());
        ver = versionRepository.save(ver);

        fp.setActivePublishedVersionId(ver.getId());
        floorPlanRepository.save(fp);

        for (int i = 0; i < objects.size(); i++) {
            Map<String, Object> m = objects.get(i);
            FloorPlanObject fpo = new FloorPlanObject();
            fpo.setFloorPlanVersionId(ver.getId());
            fpo.setObjectKey(String.valueOf(m.get("objectKey")));
            fpo.setObjectType(String.valueOf(m.get("objectType")));
            if (m.get("seatId") != null) fpo.setSeatId(UUID.fromString(String.valueOf(m.get("seatId"))));
            if (m.get("zoneId") != null) fpo.setZoneId(UUID.fromString(String.valueOf(m.get("zoneId"))));
            fpo.setLabel(String.valueOf(m.get("label")));
            fpo.setXPos(((Number) m.get("xPos")).doubleValue());
            fpo.setYPos(((Number) m.get("yPos")).doubleValue());
            fpo.setWidth(((Number) m.get("width")).doubleValue());
            fpo.setHeight(((Number) m.get("height")).doubleValue());
            fpo.setZIndex(i + 1);
            fpo.setProperties(m);
            objectRepository.save(fpo);
        }

        // Assign Seat A01 to student@libraryos.local (Aarav Patel) with paid invoice, card & active check-in
        Member student = memberRepository.findByInstitutionIdAndMemberCode(inst.getId(), "STU-2026-101").orElse(null);
        Member faculty = memberRepository.findByInstitutionIdAndMemberCode(inst.getId(), "FAC-2026-001").orElse(null);

        if (student != null && !createdSeats.isEmpty()) {
            Seat seatA01 = createdSeats.get(0);
            Instant now = Instant.now();
            Instant end = now.plus(30, ChronoUnit.DAYS);
            SeatMembership sm = saveSampleMembership(inst.getId(), mainBranch.getId(), student.getId(), monthlyFull, seatA01.getId(), fullDay.getId(), "L01", "ACTIVE", now.minus(5, ChronoUnit.DAYS), end);
            createSampleAlloc(inst.getId(), mainBranch.getId(), seatA01.getId(), student.getId(), sm.getId(), fullDay.getId(), now.minus(5, ChronoUnit.DAYS), end);
            createSampleInvoice(inst.getId(), mainBranch.getId(), student.getId(), sm.getId(), "MINV-2026-0001", new BigDecimal("1970.00"), new BigDecimal("1970.00"), "PAID", now.minus(2, ChronoUnit.DAYS));
            MembershipCard card = createSampleCard(inst.getId(), student.getId(), sm.getId(), "CARD-2026-A01", "SEATQR-DEMO-A01-AARAV", end);

            AttendanceSession att = new AttendanceSession();
            att.setInstitutionId(inst.getId());
            att.setBranchId(mainBranch.getId());
            att.setMemberId(student.getId());
            att.setSeatId(seatA01.getId());
            att.setSeatMembershipId(sm.getId());
            att.setCardId(card.getId());
            att.setCheckInAt(now.minus(95, ChronoUnit.MINUTES));
            att.setCheckInMethod("QR");
            att.setStatus("ACTIVE");
            attendanceRepository.save(att);
        }

        if (faculty != null && createdSeats.size() > 18) {
            Seat cabin1 = createdSeats.get(18);
            Instant now = Instant.now();
            Instant end = now.plus(4, ChronoUnit.DAYS);
            SeatMembership sm2 = saveSampleMembership(inst.getId(), mainBranch.getId(), faculty.getId(), monthlyMorn, cabin1.getId(), morning.getId(), "L08", "EXPIRING_SOON", now.minus(26, ChronoUnit.DAYS), end);
            createSampleAlloc(inst.getId(), mainBranch.getId(), cabin1.getId(), faculty.getId(), sm2.getId(), morning.getId(), now.minus(26, ChronoUnit.DAYS), end);
            createSampleInvoice(inst.getId(), mainBranch.getId(), faculty.getId(), sm2.getId(), "MINV-2026-0002", new BigDecimal("1162.00"), BigDecimal.ZERO, "UNPAID", now.minus(1, ChronoUnit.DAYS));
            createSampleCard(inst.getId(), faculty.getId(), sm2.getId(), "CARD-2026-C01", "SEATQR-DEMO-C01-VIKRAM", end);
        }
    }

    private SeatingZone createZone(UUID roomId, String code, String name, String type, String color) {
        SeatingZone z = new SeatingZone();
        z.setReadingRoomId(roomId);
        z.setCode(code);
        z.setName(name);
        z.setZoneType(type);
        z.setColorHex(color);
        return zoneRepository.save(z);
    }

    private SeatType createSeatType(UUID instId, String code, String name, String fee, boolean ac, boolean cabin, boolean power) {
        SeatType st = new SeatType();
        st.setInstitutionId(instId);
        st.setCode(code);
        st.setName(name);
        st.setBaseMonthlyFee(new BigDecimal(fee));
        st.setAc(ac);
        st.setCabin(cabin);
        st.setHasPowerSocket(power);
        return seatTypeRepository.save(st);
    }

    private ShiftDefinition createShift(UUID instId, UUID branchId, String code, String name, LocalTime s, LocalTime e, boolean crosses, boolean fullDay) {
        ShiftDefinition sh = new ShiftDefinition();
        sh.setInstitutionId(instId);
        sh.setBranchId(branchId);
        sh.setCode(code);
        sh.setName(name);
        sh.setStartTime(s);
        sh.setEndTime(e);
        sh.setCrossesMidnight(crosses);
        sh.setFullDay(fullDay);
        return shiftRepository.save(sh);
    }

    private MembershipPlan createPlan(UUID instId, String code, String name, String dtype, int days, String mode,
                                      UUID shiftId, UUID seatTypeId, String base, String join, String dep, String tax, int graceDays, boolean locker) {
        MembershipPlan p = new MembershipPlan();
        p.setInstitutionId(instId);
        p.setCode(code);
        p.setName(name);
        p.setDurationType(dtype);
        p.setDurationDays(days);
        p.setSeatMode(mode);
        p.setShiftId(shiftId);
        p.setSeatTypeId(seatTypeId);
        p.setBaseFee(new BigDecimal(base));
        p.setJoiningFee(new BigDecimal(join));
        p.setSecurityDeposit(new BigDecimal(dep));
        p.setTaxPercent(new BigDecimal(tax));
        p.setGraceDays(graceDays);
        p.setIncludesLocker(locker);
        return planRepository.save(p);
    }

    private Seat createSeat(UUID instId, UUID branchId, UUID roomId, UUID zoneId, UUID typeId,
                            String num, double x, double y, double w, double h, boolean accessible, boolean power, boolean locker) {
        Seat s = new Seat();
        s.setInstitutionId(instId);
        s.setBranchId(branchId);
        s.setReadingRoomId(roomId);
        s.setZoneId(zoneId);
        s.setSeatTypeId(typeId);
        s.setSeatNumber(num);
        s.setDisplayLabel(num);
        s.setXPos(x);
        s.setYPos(y);
        s.setWidth(w);
        s.setHeight(h);
        s.setAccessible(accessible);
        s.setHasPower(power);
        s.setHasLocker(locker);
        return seatRepository.save(s);
    }

    private Map<String, Object> infraObj(String key, String type, String label, double x, double y, double w, double h) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("objectKey", key);
        m.put("objectType", type);
        m.put("label", label);
        m.put("xPos", x);
        m.put("yPos", y);
        m.put("width", w);
        m.put("height", h);
        m.put("rotation", 0);
        m.put("visible", true);
        return m;
    }

    private Map<String, Object> seatObj(String key, UUID seatId, String seatNum, String type, UUID zoneId, UUID seatTypeId,
                                        double x, double y, double w, double h) {
        Map<String, Object> m = infraObj(key, type, seatNum, x, y, w, h);
        m.put("seatId", seatId.toString());
        m.put("seatNumber", seatNum);
        if (zoneId != null) m.put("zoneId", zoneId.toString());
        if (seatTypeId != null) m.put("seatTypeId", seatTypeId.toString());
        return m;
    }

    private SeatMembership saveSampleMembership(UUID instId, UUID branchId, UUID memberId, MembershipPlan plan,
                                                UUID seatId, UUID shiftId, String locker, String status, Instant start, Instant end) {
        SeatMembership sm = new SeatMembership();
        sm.setInstitutionId(instId);
        sm.setBranchId(branchId);
        sm.setMemberId(memberId);
        sm.setPlanId(plan.getId());
        sm.setSeatId(seatId);
        sm.setShiftId(shiftId);
        sm.setLockerNumber(locker);
        sm.setStatus(status);
        sm.setStartAt(start);
        sm.setEndAt(end);
        sm.setAgreedBaseFee(plan.getBaseFee());
        sm.setAgreedJoiningFee(plan.getJoiningFee());
        sm.setAgreedDeposit(plan.getSecurityDeposit());
        sm.setAgreedTotalFee(MoneyUtils.scale(plan.getBaseFee().add(plan.getJoiningFee())));
        return seatMembershipRepository.save(sm);
    }

    private void createSampleAlloc(UUID instId, UUID branchId, UUID seatId, UUID memberId, UUID msId, UUID shiftId, Instant start, Instant end) {
        SeatAllocation a = new SeatAllocation();
        a.setInstitutionId(instId);
        a.setBranchId(branchId);
        a.setSeatId(seatId);
        a.setMemberId(memberId);
        a.setSeatMembershipId(msId);
        a.setShiftId(shiftId);
        a.setAllocationType("MONTHLY");
        a.setStartAt(start);
        a.setEndAt(end);
        a.setStatus("ACTIVE");
        a = allocationRepository.save(a);

        SeatBookingOccurrence occ = new SeatBookingOccurrence();
        occ.setInstitutionId(instId);
        occ.setSeatId(seatId);
        occ.setAllocationId(a.getId());
        occ.setMemberId(memberId);
        occ.setShiftId(shiftId);
        occ.setOccurrenceDate(LocalDate.now());
        occ.setStartAt(start);
        occ.setEndAt(end);
        occ.setStatus("BOOKED");
        occurrenceRepository.save(occ);
    }

    private void createSampleInvoice(UUID instId, UUID branchId, UUID memberId, UUID msId, String num,
                                     BigDecimal total, BigDecimal paid, String status, Instant dueAt) {
        MembershipInvoice inv = new MembershipInvoice();
        inv.setInstitutionId(instId);
        inv.setBranchId(branchId);
        inv.setMemberId(memberId);
        inv.setSeatMembershipId(msId);
        inv.setInvoiceNumber(num);
        inv.setBillingPeriodStart(LocalDate.now().minusDays(5));
        inv.setBillingPeriodEnd(LocalDate.now().plusDays(25));
        inv.setSubtotal(total);
        inv.setTotalAmount(total);
        inv.setPaidAmount(paid);
        inv.setStatus(status);
        inv.setDueAt(dueAt);
        inv = invoiceRepository.save(inv);

        MembershipInvoiceItem item = new MembershipInvoiceItem();
        item.setInvoiceId(inv.getId());
        item.setDescription("Study Hall Seat Membership");
        item.setQuantity(1);
        item.setUnitAmount(total);
        item.setTotalAmount(total);
        invoiceItemRepository.save(item);
    }

    private MembershipCard createSampleCard(UUID instId, UUID memberId, UUID msId, String num, String qr, Instant exp) {
        MembershipCard card = new MembershipCard();
        card.setInstitutionId(instId);
        card.setMemberId(memberId);
        card.setSeatMembershipId(msId);
        card.setCardNumber(num);
        card.setQrToken(qr);
        card.setStatus("ACTIVE");
        card.setExpiresAt(exp);
        return cardRepository.save(card);
    }
}
