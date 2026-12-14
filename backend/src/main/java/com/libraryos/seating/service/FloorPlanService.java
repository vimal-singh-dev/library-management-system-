package com.libraryos.seating.service;

import com.libraryos.iam.domain.Branch;
import com.libraryos.iam.domain.User;
import com.libraryos.iam.repository.BranchRepository;
import com.libraryos.iam.repository.UserRepository;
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
import com.libraryos.shared.security.SecurityUtils;
import com.libraryos.shared.security.UserPrincipal;
import com.libraryos.shared.util.MoneyUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class FloorPlanService {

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
    private final SeatMembershipRepository seatMembershipRepository;
    private final SeatAllocationRepository allocationRepository;
    private final SeatBookingOccurrenceRepository occurrenceRepository;
    private final SeatReservationRepository reservationRepository;
    private final MembershipInvoiceRepository invoiceRepository;
    private final AttendanceSessionRepository attendanceRepository;
    private final SeatMaintenanceRecordRepository maintenanceRepository;
    private final BranchRepository branchRepository;
    private final MemberRepository memberRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final SeatingRealtimePublisher realtimePublisher;

    public FloorPlanService(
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
            SeatMembershipRepository seatMembershipRepository,
            SeatAllocationRepository allocationRepository,
            SeatBookingOccurrenceRepository occurrenceRepository,
            SeatReservationRepository reservationRepository,
            MembershipInvoiceRepository invoiceRepository,
            AttendanceSessionRepository attendanceRepository,
            SeatMaintenanceRecordRepository maintenanceRepository,
            BranchRepository branchRepository,
            MemberRepository memberRepository,
            UserRepository userRepository,
            AuditService auditService,
            SeatingRealtimePublisher realtimePublisher
    ) {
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
        this.seatMembershipRepository = seatMembershipRepository;
        this.allocationRepository = allocationRepository;
        this.occurrenceRepository = occurrenceRepository;
        this.reservationRepository = reservationRepository;
        this.invoiceRepository = invoiceRepository;
        this.attendanceRepository = attendanceRepository;
        this.maintenanceRepository = maintenanceRepository;
        this.branchRepository = branchRepository;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.realtimePublisher = realtimePublisher;
    }

    public List<Building> listBuildings(UUID branchId) {
        UserPrincipal p = SecurityUtils.requirePrincipal();
        if (branchId != null) {
            Branch b = requireBranch(branchId);
            SecurityUtils.assertBranchOrAdminAccess(b.getId());
            return buildingRepository.findByBranchIdAndIsActiveTrueOrderByNameAsc(branchId);
        }
        return buildingRepository.findByInstitutionIdOrderByNameAsc(p.getInstitutionId());
    }

    @Transactional
    public Building createBuilding(CreateBuildingRequest req) {
        Branch branch = requireBranch(req.branchId());
        SecurityUtils.assertBranchOrAdminAccess(branch.getId());
        buildingRepository.findByBranchIdAndCode(branch.getId(), req.code().trim().toUpperCase())
                .ifPresent(b -> { throw new ConflictException("BUILDING_EXISTS", "Building code already exists in branch"); });

        Building building = new Building();
        building.setInstitutionId(branch.getInstitutionId());
        building.setBranchId(branch.getId());
        building.setCode(req.code().trim().toUpperCase());
        building.setName(req.name().trim());
        building.setAddress(req.address());
        Building saved = buildingRepository.save(building);
        auditService.log("BUILDING_CREATED", "Building", saved.getId().toString(), Map.of("code", saved.getCode()));
        return saved;
    }

    public List<Floor> listFloors(UUID buildingId) {
        Building building = buildingRepository.findById(buildingId)
                .orElseThrow(() -> new ResourceNotFoundException("Building not found"));
        SecurityUtils.assertInstitutionAccess(building.getInstitutionId());
        return floorRepository.findByBuildingIdAndIsActiveTrueOrderByFloorNumberAsc(buildingId);
    }

    @Transactional
    public Floor createFloor(CreateFloorRequest req) {
        Building building = buildingRepository.findById(req.buildingId())
                .orElseThrow(() -> new ResourceNotFoundException("Building not found"));
        SecurityUtils.assertInstitutionAccess(building.getInstitutionId());
        SecurityUtils.assertBranchOrAdminAccess(building.getBranchId());
        floorRepository.findByBuildingIdAndFloorNumber(building.getId(), req.floorNumber())
                .ifPresent(f -> { throw new ConflictException("FLOOR_EXISTS", "Floor number already exists"); });

        Floor floor = new Floor();
        floor.setBuildingId(building.getId());
        floor.setFloorNumber(req.floorNumber());
        floor.setName(req.name().trim());
        return floorRepository.save(floor);
    }

    public List<ReadingRoom> listRooms(UUID floorId) {
        Floor floor = floorRepository.findById(floorId)
                .orElseThrow(() -> new ResourceNotFoundException("Floor not found"));
        Building building = buildingRepository.findById(floor.getBuildingId())
                .orElseThrow(() -> new ResourceNotFoundException("Building not found"));
        SecurityUtils.assertInstitutionAccess(building.getInstitutionId());
        return roomRepository.findByFloorIdAndIsActiveTrueOrderByNameAsc(floorId);
    }

    @Transactional
    public ReadingRoom createRoom(CreateRoomRequest req) {
        Floor floor = floorRepository.findById(req.floorId())
                .orElseThrow(() -> new ResourceNotFoundException("Floor not found"));
        Building building = buildingRepository.findById(floor.getBuildingId())
                .orElseThrow(() -> new ResourceNotFoundException("Building not found"));
        SecurityUtils.assertInstitutionAccess(building.getInstitutionId());
        SecurityUtils.assertBranchOrAdminAccess(building.getBranchId());
        roomRepository.findByFloorIdAndCode(floor.getId(), req.code().trim().toUpperCase())
                .ifPresent(r -> { throw new ConflictException("ROOM_EXISTS", "Room code already exists on floor"); });

        ReadingRoom room = new ReadingRoom();
        room.setFloorId(floor.getId());
        room.setCode(req.code().trim().toUpperCase());
        room.setName(req.name().trim());
        room.setRoomType(req.roomType() != null ? req.roomType() : "READING_HALL");
        room.setWidthPx(req.widthPx() > 0 ? req.widthPx() : 1200);
        room.setHeightPx(req.heightPx() > 0 ? req.heightPx() : 800);
        room.setGridSize(req.gridSize() > 0 ? req.gridSize() : 20);
        ReadingRoom saved = roomRepository.save(room);

        // Automatically initialize floor plan container
        FloorPlan fp = new FloorPlan();
        fp.setInstitutionId(building.getInstitutionId());
        fp.setBranchId(building.getBranchId());
        fp.setReadingRoomId(saved.getId());
        fp.setName(saved.getName() + " Plan");
        FloorPlan savedFp = floorPlanRepository.save(fp);

        FloorPlanVersion v1 = new FloorPlanVersion();
        v1.setFloorPlanId(savedFp.getId());
        v1.setVersionNumber(1);
        v1.setStatus("DRAFT");
        v1.setCanvasWidth(saved.getWidthPx());
        v1.setCanvasHeight(saved.getHeightPx());
        v1.setGridSize(saved.getGridSize());
        v1.setCreatedBy(SecurityUtils.requirePrincipal().getUserId());
        versionRepository.save(v1);

        return saved;
    }

    public List<SeatingZone> listZones(UUID readingRoomId) {
        requireRoomBranch(readingRoomId);
        return zoneRepository.findByReadingRoomIdOrderByNameAsc(readingRoomId);
    }

    @Transactional
    public SeatingZone createZone(CreateZoneRequest req) {
        Branch branch = requireRoomBranch(req.readingRoomId());
        SecurityUtils.assertBranchOrAdminAccess(branch.getId());
        SeatingZone zone = new SeatingZone();
        zone.setReadingRoomId(req.readingRoomId());
        zone.setCode(req.code().trim().toUpperCase());
        zone.setName(req.name().trim());
        zone.setZoneType(req.zoneType() != null ? req.zoneType() : "SILENT");
        zone.setColorHex(req.colorHex() != null ? req.colorHex() : "#3730A3");
        return zoneRepository.save(zone);
    }

    public List<SeatType> listSeatTypes() {
        UserPrincipal p = SecurityUtils.requirePrincipal();
        return seatTypeRepository.findByInstitutionIdOrderByNameAsc(p.getInstitutionId());
    }

    @Transactional
    public SeatType createSeatType(CreateSeatTypeRequest req) {
        UserPrincipal p = SecurityUtils.requirePrincipal();
        seatTypeRepository.findByInstitutionIdAndCode(p.getInstitutionId(), req.code().trim().toUpperCase())
                .ifPresent(st -> { throw new ConflictException("SEAT_TYPE_EXISTS", "Seat type code already exists"); });
        SeatType st = new SeatType();
        st.setInstitutionId(p.getInstitutionId());
        st.setCode(req.code().trim().toUpperCase());
        st.setName(req.name().trim());
        st.setBaseMonthlyFee(MoneyUtils.scale(req.baseMonthlyFee()));
        st.setAc(req.isAc());
        st.setCabin(req.isCabin());
        st.setHasPowerSocket(req.hasPowerSocket());
        st.setDescription(req.description());
        return seatTypeRepository.save(st);
    }

    public Map<String, Object> getFloorPlanDetails(UUID readingRoomId) {
        Branch branch = requireRoomBranch(readingRoomId);
        FloorPlan fp = floorPlanRepository.findByReadingRoomId(readingRoomId)
                .orElseThrow(() -> new ResourceNotFoundException("Floor plan not found for room"));
        List<FloorPlanVersion> versions = versionRepository.findByFloorPlanIdOrderByVersionNumberDesc(fp.getId());
        List<Seat> seats = seatRepository.findByReadingRoomIdAndIsActiveTrueOrderBySeatNumberAsc(readingRoomId);
        List<SeatingZone> zones = zoneRepository.findByReadingRoomIdOrderByNameAsc(readingRoomId);
        return Map.of(
                "floorPlan", fp,
                "branchId", branch.getId(),
                "versions", versions,
                "seats", seats,
                "zones", zones
        );
    }

    public List<FloorPlan> listFloorPlans(UUID branchId) {
        UserPrincipal p = SecurityUtils.requirePrincipal();
        if (branchId != null) {
            Branch b = requireBranch(branchId);
            SecurityUtils.assertBranchOrAdminAccess(b.getId());
            return floorPlanRepository.findByBranchIdOrderByNameAsc(branchId);
        }
        return floorPlanRepository.findByInstitutionIdOrderByNameAsc(p.getInstitutionId());
    }

    @Transactional
    public FloorPlanVersion saveDraft(UUID floorPlanId, FloorPlanSaveDraftRequest req) {
        FloorPlan fp = floorPlanRepository.findById(floorPlanId)
                .orElseThrow(() -> new ResourceNotFoundException("Floor plan not found"));
        SecurityUtils.assertInstitutionAccess(fp.getInstitutionId());
        SecurityUtils.assertBranchOrAdminAccess(fp.getBranchId());

        FloorPlanVersion draft = versionRepository.findByFloorPlanIdAndStatus(fp.getId(), "DRAFT")
                .orElseGet(() -> {
                    int nextNum = versionRepository.findTopByFloorPlanIdOrderByVersionNumberDesc(fp.getId())
                            .map(v -> v.getVersionNumber() + 1).orElse(1);
                    FloorPlanVersion v = new FloorPlanVersion();
                    v.setFloorPlanId(fp.getId());
                    v.setVersionNumber(nextNum);
                    v.setStatus("DRAFT");
                    return v;
                });

        draft.setCanvasWidth(req.canvasWidth() > 0 ? req.canvasWidth() : 1200);
        draft.setCanvasHeight(req.canvasHeight() > 0 ? req.canvasHeight() : 800);
        draft.setGridSize(req.gridSize() > 0 ? req.gridSize() : 20);
        draft.setLayoutJson(req.objects());
        draft.setNotes(req.notes());
        draft.setCreatedBy(SecurityUtils.requirePrincipal().getUserId());
        return versionRepository.save(draft);
    }

    @Transactional
    public FloorPlanVersion publishFloorPlan(UUID floorPlanId, UUID versionId) {
        FloorPlan fp = floorPlanRepository.findById(floorPlanId)
                .orElseThrow(() -> new ResourceNotFoundException("Floor plan not found"));
        SecurityUtils.assertInstitutionAccess(fp.getInstitutionId());
        SecurityUtils.assertBranchOrAdminAccess(fp.getBranchId());

        FloorPlanVersion target = versionId != null
                ? versionRepository.findById(versionId).orElseThrow(() -> new ResourceNotFoundException("Floor plan version not found"))
                : versionRepository.findByFloorPlanIdAndStatus(fp.getId(), "DRAFT")
                .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, "NO_DRAFT", "No draft version found to publish"));

        if (!target.getFloorPlanId().equals(fp.getId())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_VERSION", "Version does not belong to floor plan");
        }

        // Pre-validate all seat numbers in layout before saving
        Set<String> preCheck = new HashSet<>();
        for (Map<String, Object> raw : target.getLayoutJson()) {
            String objectType = String.valueOf(raw.getOrDefault("objectType", "SEAT"));
            if ("SEAT".equals(objectType) || "CABIN".equals(objectType) || "ACCESSIBLE_SEAT".equals(objectType)) {
                String lbl = raw.get("label") != null ? String.valueOf(raw.get("label")) : null;
                String sn = raw.get("seatNumber") != null ? String.valueOf(raw.get("seatNumber")).trim() : (lbl != null ? lbl.trim() : null);
                if (sn == null || sn.isBlank()) {
                    throw new BusinessException(HttpStatus.BAD_REQUEST, "MISSING_SEAT_NUMBER", "Every seat object must have a seatNumber before publishing");
                }
                if (!preCheck.add(sn.toUpperCase())) {
                    throw new ConflictException("DUPLICATE_SEAT_NUMBER", "Duplicate seat number in floor plan: " + sn);
                }
            }
        }

        // Sync seats referenced or newly created in layout JSON, and validate no active seat deletion
        Set<UUID> retainedSeatIds = new HashSet<>();
        List<Map<String, Object>> normalizedObjects = new ArrayList<>();
        Set<String> seenSeatNumbers = new HashSet<>();

        for (int i = 0; i < target.getLayoutJson().size(); i++) {
            Map<String, Object> raw = new HashMap<>(target.getLayoutJson().get(i));
            String objectType = String.valueOf(raw.getOrDefault("objectType", "SEAT"));
            double x = toDouble(raw.get("xPos"), 40);
            double y = toDouble(raw.get("yPos"), 40);
            double w = toDouble(raw.get("width"), 60);
            double h = toDouble(raw.get("height"), 40);
            double rot = toDouble(raw.get("rotation"), 0);
            String label = raw.get("label") != null ? String.valueOf(raw.get("label")) : null;

            if ("SEAT".equals(objectType) || "CABIN".equals(objectType) || "ACCESSIBLE_SEAT".equals(objectType)) {
                String seatNum = raw.get("seatNumber") != null ? String.valueOf(raw.get("seatNumber")).trim() : (label != null ? label.trim() : null);
                if (seatNum == null || seatNum.isBlank()) {
                    throw new BusinessException(HttpStatus.BAD_REQUEST, "MISSING_SEAT_NUMBER", "Every seat object must have a seatNumber before publishing");
                }
                if (!seenSeatNumbers.add(seatNum.toUpperCase())) {
                    throw new ConflictException("DUPLICATE_SEAT_NUMBER", "Duplicate seat number in floor plan: " + seatNum);
                }

                UUID seatId = raw.get("seatId") != null && !String.valueOf(raw.get("seatId")).isBlank()
                        ? UUID.fromString(String.valueOf(raw.get("seatId")))
                        : null;

                Seat seat;
                if (seatId != null) {
                    seat = seatRepository.findById(seatId)
                            .orElseThrow(() -> new ResourceNotFoundException("Referenced seat not found: " + seatId));
                } else {
                    seat = seatRepository.findByReadingRoomIdAndSeatNumber(fp.getReadingRoomId(), seatNum)
                            .orElseGet(Seat::new);
                    seat.setInstitutionId(fp.getInstitutionId());
                    seat.setBranchId(fp.getBranchId());
                    seat.setReadingRoomId(fp.getReadingRoomId());
                }
                seat.setSeatNumber(seatNum);
                seat.setDisplayLabel(label != null ? label : seatNum);
                seat.setXPos(x);
                seat.setYPos(y);
                seat.setWidth(w);
                seat.setHeight(h);
                seat.setRotation(rot);
                seat.setAccessible("ACCESSIBLE_SEAT".equals(objectType) || Boolean.TRUE.equals(raw.get("isAccessible")));
                seat.setHasPower(!Boolean.FALSE.equals(raw.get("hasPower")));
                seat.setHasLocker(Boolean.TRUE.equals(raw.get("hasLocker")));
                if (raw.get("zoneId") != null && !String.valueOf(raw.get("zoneId")).isBlank()) {
                    seat.setZoneId(UUID.fromString(String.valueOf(raw.get("zoneId"))));
                }
                if (raw.get("seatTypeId") != null && !String.valueOf(raw.get("seatTypeId")).isBlank()) {
                    seat.setSeatTypeId(UUID.fromString(String.valueOf(raw.get("seatTypeId"))));
                }
                seat.setActive(true);
                seat.setUpdatedAt(Instant.now());
                seat = seatRepository.save(seat);
                raw.put("seatId", seat.getId().toString());
                raw.put("seatNumber", seat.getSeatNumber());
                retainedSeatIds.add(seat.getId());
            }
            normalizedObjects.add(raw);
        }

        // Prevent removing seats that still have active memberships, allocations, or future reservations
        List<Seat> existingActiveSeats = seatRepository.findByReadingRoomIdAndIsActiveTrueOrderBySeatNumberAsc(fp.getReadingRoomId());
        for (Seat existing : existingActiveSeats) {
            if (!retainedSeatIds.contains(existing.getId())) {
                assertSeatSafeToDelete(existing);
                existing.setActive(false);
                existing.setUpdatedAt(Instant.now());
                seatRepository.save(existing);
            }
        }

        versionRepository.findByFloorPlanIdAndStatus(fp.getId(), "PUBLISHED").ifPresent(prev -> {
            prev.setStatus("ARCHIVED");
            versionRepository.save(prev);
        });

        target.setLayoutJson(normalizedObjects);
        target.setStatus("PUBLISHED");
        target.setPublishedBy(SecurityUtils.requirePrincipal().getUserId());
        target.setPublishedAt(Instant.now());
        FloorPlanVersion published = versionRepository.save(target);

        objectRepository.deleteByFloorPlanVersionId(published.getId());
        for (int i = 0; i < normalizedObjects.size(); i++) {
            Map<String, Object> objMap = normalizedObjects.get(i);
            FloorPlanObject obj = new FloorPlanObject();
            obj.setFloorPlanVersionId(published.getId());
            obj.setObjectKey(String.valueOf(objMap.getOrDefault("objectKey", "obj-" + i)));
            obj.setObjectType(String.valueOf(objMap.getOrDefault("objectType", "SEAT")));
            if (objMap.get("seatId") != null && !String.valueOf(objMap.get("seatId")).isBlank()) {
                obj.setSeatId(UUID.fromString(String.valueOf(objMap.get("seatId"))));
            }
            if (objMap.get("zoneId") != null && !String.valueOf(objMap.get("zoneId")).isBlank()) {
                obj.setZoneId(UUID.fromString(String.valueOf(objMap.get("zoneId"))));
            }
            obj.setLabel(objMap.get("label") != null ? String.valueOf(objMap.get("label")) : null);
            obj.setXPos(toDouble(objMap.get("xPos"), 40));
            obj.setYPos(toDouble(objMap.get("yPos"), 40));
            obj.setWidth(toDouble(objMap.get("width"), 60));
            obj.setHeight(toDouble(objMap.get("height"), 40));
            obj.setRotation(toDouble(objMap.get("rotation"), 0));
            obj.setVisible(!Boolean.FALSE.equals(objMap.get("visible")));
            obj.setZIndex(i + 1);
            obj.setProperties(objMap);
            objectRepository.save(obj);
        }

        fp.setActivePublishedVersionId(published.getId());
        fp.setUpdatedAt(Instant.now());
        floorPlanRepository.save(fp);

        auditService.log("FLOOR_PLAN_PUBLISHED", "FloorPlanVersion", published.getId().toString(),
                Map.of("floorPlanId", fp.getId().toString(), "versionNumber", published.getVersionNumber(), "seatCount", retainedSeatIds.size()));
        realtimePublisher.publishBranchEvent(fp.getBranchId(), "FLOOR_PLAN_PUBLISHED", null, fp.getReadingRoomId(), "PUBLISHED");
        return published;
    }

    @Transactional
    public FloorPlanVersion restoreVersionToDraft(UUID floorPlanId, UUID sourceVersionId) {
        FloorPlan fp = floorPlanRepository.findById(floorPlanId)
                .orElseThrow(() -> new ResourceNotFoundException("Floor plan not found"));
        SecurityUtils.assertInstitutionAccess(fp.getInstitutionId());
        SecurityUtils.assertBranchOrAdminAccess(fp.getBranchId());

        FloorPlanVersion source = versionRepository.findById(sourceVersionId)
                .orElseThrow(() -> new ResourceNotFoundException("Version not found"));
        if (!source.getFloorPlanId().equals(fp.getId())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_VERSION", "Version belongs to another floor plan");
        }
        FloorPlanSaveDraftRequest req = new FloorPlanSaveDraftRequest(
                source.getCanvasWidth(),
                source.getCanvasHeight(),
                source.getGridSize(),
                source.getLayoutJson(),
                "Restored from v" + source.getVersionNumber()
        );
        return saveDraft(fp.getId(), req);
    }

    @Transactional
    public Seat createSeat(CreateSeatRequest req) {
        Branch branch = requireRoomBranch(req.readingRoomId());
        SecurityUtils.assertBranchOrAdminAccess(branch.getId());
        seatRepository.findByReadingRoomIdAndSeatNumber(req.readingRoomId(), req.seatNumber().trim())
                .filter(Seat::isActive)
                .ifPresent(s -> { throw new ConflictException("SEAT_EXISTS", "Seat number already exists in room"); });

        Seat seat = new Seat();
        seat.setInstitutionId(branch.getInstitutionId());
        seat.setBranchId(branch.getId());
        seat.setReadingRoomId(req.readingRoomId());
        seat.setZoneId(req.zoneId());
        seat.setSeatTypeId(req.seatTypeId());
        seat.setSeatNumber(req.seatNumber().trim());
        seat.setDisplayLabel(req.displayLabel() != null ? req.displayLabel() : req.seatNumber().trim());
        seat.setAccessible(req.isAccessible());
        seat.setHasPower(req.hasPower());
        seat.setHasLocker(req.hasLocker());
        seat.setXPos(req.xPos());
        seat.setYPos(req.yPos());
        seat.setWidth(req.width() > 0 ? req.width() : 60);
        seat.setHeight(req.height() > 0 ? req.height() : 40);
        seat.setRotation(req.rotation());
        Seat saved = seatRepository.save(seat);
        realtimePublisher.publishBranchEvent(branch.getId(), "SEAT_CREATED", saved.getId(), saved.getReadingRoomId(), "GOOD");
        return saved;
    }

    @Transactional
    public List<Seat> bulkGenerateSeats(BulkGenerateSeatsRequest req) {
        Branch branch = requireRoomBranch(req.readingRoomId());
        SecurityUtils.assertBranchOrAdminAccess(branch.getId());

        List<Seat> created = new ArrayList<>();
        int counter = req.startNumber();
        for (int r = 0; r < req.rows(); r++) {
            for (int c = 0; c < req.columns(); c++) {
                String seatNum = req.prefix().trim() + String.format("%02d", counter++);
                if (seatRepository.findByReadingRoomIdAndSeatNumber(req.readingRoomId(), seatNum).isPresent()) {
                    throw new ConflictException("SEAT_EXISTS", "Seat number collision during bulk generation: " + seatNum);
                }
                Seat seat = new Seat();
                seat.setInstitutionId(branch.getInstitutionId());
                seat.setBranchId(branch.getId());
                seat.setReadingRoomId(req.readingRoomId());
                seat.setZoneId(req.zoneId());
                seat.setSeatTypeId(req.seatTypeId());
                seat.setSeatNumber(seatNum);
                seat.setDisplayLabel(seatNum);
                seat.setXPos(req.startX() + c * (req.seatWidth() + req.gapX()));
                seat.setYPos(req.startY() + r * (req.seatHeight() + req.gapY()));
                seat.setWidth(req.seatWidth() > 0 ? req.seatWidth() : 60);
                seat.setHeight(req.seatHeight() > 0 ? req.seatHeight() : 40);
                seat.setHasPower(req.hasPower());
                seat.setAccessible(req.isAccessible());
                created.add(seatRepository.save(seat));
            }
        }
        realtimePublisher.publishBranchEvent(branch.getId(), "SEATS_BULK_CREATED", null, req.readingRoomId(), "BULK");
        return created;
    }

    @Transactional
    public void removeSeat(UUID seatId) {
        Seat seat = seatRepository.findByIdForUpdate(seatId)
                .orElseThrow(() -> new ResourceNotFoundException("Seat not found"));
        SecurityUtils.assertInstitutionAccess(seat.getInstitutionId());
        SecurityUtils.assertBranchOrAdminAccess(seat.getBranchId());
        assertSeatSafeToDelete(seat);
        seat.setActive(false);
        seat.setUpdatedAt(Instant.now());
        seatRepository.save(seat);
        auditService.log("SEAT_REMOVED", "Seat", seatId.toString(), Map.of("seatNumber", seat.getSeatNumber()));
        realtimePublisher.publishBranchEvent(seat.getBranchId(), "SEAT_REMOVED", seatId, seat.getReadingRoomId(), "REMOVED");
    }

    @Transactional
    public Seat setMaintenance(UUID seatId, MaintenanceRequest req) {
        Seat seat = seatRepository.findByIdForUpdate(seatId)
                .orElseThrow(() -> new ResourceNotFoundException("Seat not found"));
        SecurityUtils.assertInstitutionAccess(seat.getInstitutionId());
        SecurityUtils.assertBranchOrAdminAccess(seat.getBranchId());

        if (req.resolve()) {
            seat.setPhysicalCondition("GOOD");
            maintenanceRepository.findBySeatIdOrderByStartedAtDesc(seatId).stream()
                    .filter(m -> !"RESOLVED".equals(m.getStatus()))
                    .forEach(m -> {
                        m.setStatus("RESOLVED");
                        m.setResolvedAt(Instant.now());
                        maintenanceRepository.save(m);
                    });
        } else {
            seat.setPhysicalCondition("MAINTENANCE");
            SeatMaintenanceRecord rec = new SeatMaintenanceRecord();
            rec.setSeatId(seatId);
            rec.setReportedBy(SecurityUtils.requirePrincipal().getUserId());
            rec.setIssueType(req.issueType());
            rec.setDescription(req.description());
            rec.setStatus("OPEN");
            maintenanceRepository.save(rec);
        }
        seat.setUpdatedAt(Instant.now());
        Seat saved = seatRepository.save(seat);
        realtimePublisher.publishBranchEvent(seat.getBranchId(), "SEAT_MAINTENANCE_UPDATED", seatId, seat.getReadingRoomId(), saved.getPhysicalCondition());
        return saved;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getLiveDashboard(UUID branchId, UUID readingRoomId, Instant atTime, UUID shiftId, boolean sanitizeForMember) {
        UserPrincipal principal = SecurityUtils.requirePrincipal();
        Instant targetTime = atTime != null ? atTime : Instant.now();

        List<Seat> seats;
        UUID resolvedBranchId = branchId;
        if (readingRoomId != null) {
            Branch b = requireRoomBranch(readingRoomId);
            resolvedBranchId = b.getId();
            seats = seatRepository.findByReadingRoomIdAndIsActiveTrueOrderBySeatNumberAsc(readingRoomId);
        } else if (branchId != null) {
            Branch b = requireBranch(branchId);
            SecurityUtils.assertInstitutionAccess(b.getInstitutionId());
            seats = seatRepository.findByBranchIdAndIsActiveTrueOrderBySeatNumberAsc(branchId);
        } else {
            resolvedBranchId = principal.getBranchId();
            seats = resolvedBranchId != null
                    ? seatRepository.findByBranchIdAndIsActiveTrueOrderBySeatNumberAsc(resolvedBranchId)
                    : seatRepository.findByInstitutionIdAndIsActiveTrue(principal.getInstitutionId());
        }

        if (resolvedBranchId != null && !sanitizeForMember) {
            SecurityUtils.assertBranchOrAdminAccess(resolvedBranchId);
        }

        Map<UUID, SeatingZone> zonesById = readingRoomId != null
                ? zoneRepository.findByReadingRoomIdOrderByNameAsc(readingRoomId).stream()
                .collect(Collectors.toMap(SeatingZone::getId, Function.identity()))
                : Map.of();
        Map<UUID, SeatType> seatTypesById = seatTypeRepository.findByInstitutionIdOrderByNameAsc(principal.getInstitutionId()).stream()
                .collect(Collectors.toMap(SeatType::getId, Function.identity()));
        Map<UUID, ShiftDefinition> shiftsById = shiftRepository.findByInstitutionIdAndIsActiveTrueOrderByStartTimeAsc(principal.getInstitutionId()).stream()
                .collect(Collectors.toMap(ShiftDefinition::getId, Function.identity()));
        Map<UUID, MembershipPlan> plansById = planRepository.findByInstitutionIdAndIsActiveTrueOrderByBaseFeeAsc(principal.getInstitutionId()).stream()
                .collect(Collectors.toMap(MembershipPlan::getId, Function.identity()));

        List<AttendanceSession> activeAttendance = resolvedBranchId != null
                ? attendanceRepository.findByBranchIdAndStatusOrderByCheckInAtDesc(resolvedBranchId, "ACTIVE")
                : List.of();
        Map<UUID, AttendanceSession> activeByMember = new HashMap<>();
        Map<UUID, AttendanceSession> activeBySeat = new HashMap<>();
        for (AttendanceSession att : activeAttendance) {
            if (att.getMemberId() != null) activeByMember.put(att.getMemberId(), att);
            if (att.getSeatId() != null) activeBySeat.put(att.getSeatId(), att);
        }

        List<LiveSeatView> views = new ArrayList<>();
        for (Seat seat : seats) {
            List<SeatAllocation> overlappingAllocs = allocationRepository.findOverlappingActive(
                    seat.getId(), targetTime, targetTime.plusSeconds(60));
            if (shiftId != null) {
                overlappingAllocs = overlappingAllocs.stream()
                        .filter(a -> shiftId.equals(a.getShiftId()) || a.getShiftId() == null)
                        .toList();
            }

            List<SeatReservation> reservations = reservationRepository.findConflictingReservations(
                    seat.getId(), targetTime, targetTime.plusSeconds(60));
            SeatAllocation activeAlloc = overlappingAllocs.isEmpty() ? null : overlappingAllocs.get(0);
            SeatMembership membership = activeAlloc != null && activeAlloc.getSeatMembershipId() != null
                    ? seatMembershipRepository.findById(activeAlloc.getSeatMembershipId()).orElse(null)
                    : null;

            String bookingAvailability = "AVAILABLE";
            if (!"GOOD".equals(seat.getPhysicalCondition())) {
                bookingAvailability = seat.getPhysicalCondition();
            } else if (activeAlloc != null) {
                bookingAvailability = "ASSIGNED";
            } else if (!reservations.isEmpty()) {
                bookingAvailability = "RESERVED";
            }

            String membershipStatus = membership != null ? membership.getStatus() : "NONE";
            AttendanceSession att = activeAlloc != null
                    ? activeByMember.get(activeAlloc.getMemberId())
                    : activeBySeat.get(seat.getId());
            String attendanceStatus = att != null ? "CHECKED_IN" : (membership != null ? "ABSENT" : "NONE");

            BigDecimal outstanding = BigDecimal.ZERO;
            Instant nextDue = null;
            String paymentStatus = "NONE";
            if (membership != null && !sanitizeForMember) {
                List<MembershipInvoice> invoices = invoiceRepository.findBySeatMembershipIdOrderByCreatedAtDesc(membership.getId());
                for (MembershipInvoice inv : invoices) {
                    if ("UNPAID".equals(inv.getStatus()) || "PARTIALLY_PAID".equals(inv.getStatus())) {
                        outstanding = outstanding.add(inv.getOutstanding());
                        if (nextDue == null || inv.getDueAt().isBefore(nextDue)) {
                            nextDue = inv.getDueAt();
                        }
                    }
                }
                if (outstanding.compareTo(BigDecimal.ZERO) > 0) {
                    paymentStatus = nextDue != null && nextDue.isBefore(Instant.now()) ? "OVERDUE" : "DUE";
                } else if (!invoices.isEmpty()) {
                    paymentStatus = "PAID";
                }
            }

            String reservationStatus = reservations.isEmpty() ? "NONE" : reservations.get(0).getStatus();

            // Determine visual badge state (multi-dimensional; color + semantic code)
            String visualStatus = resolveVisualStatus(seat.getPhysicalCondition(), bookingAvailability,
                    membershipStatus, attendanceStatus, paymentStatus, reservationStatus, membership);

            String memberCode = null;
            String memberName = null;
            String memberPhone = null;
            String memberEmail = null;
            if (activeAlloc != null && !sanitizeForMember) {
                Member m = memberRepository.findById(activeAlloc.getMemberId()).orElse(null);
                if (m != null) {
                    memberCode = m.getMemberCode();
                    User u = userRepository.findById(m.getUserId()).orElse(null);
                    if (u != null) {
                        memberName = u.getFullName();
                        memberPhone = u.getPhone();
                        memberEmail = u.getEmail();
                    }
                }
            }

            SeatingZone zone = seat.getZoneId() != null ? zonesById.get(seat.getZoneId()) : null;
            SeatType seatType = seat.getSeatTypeId() != null ? seatTypesById.get(seat.getSeatTypeId()) : null;
            MembershipPlan plan = membership != null ? plansById.get(membership.getPlanId()) : null;
            UUID effShiftId = activeAlloc != null ? activeAlloc.getShiftId() : (membership != null ? membership.getShiftId() : null);
            ShiftDefinition shift = effShiftId != null ? shiftsById.get(effShiftId) : null;

            views.add(new LiveSeatView(
                    seat.getId(),
                    seat.getSeatNumber(),
                    seat.getDisplayLabel(),
                    seat.getReadingRoomId(),
                    seat.getZoneId(),
                    zone != null ? zone.getName() : null,
                    zone != null ? zone.getColorHex() : null,
                    seat.getSeatTypeId(),
                    seatType != null ? seatType.getName() : null,
                    seat.getXPos(),
                    seat.getYPos(),
                    seat.getWidth(),
                    seat.getHeight(),
                    seat.getRotation(),
                    seat.isAccessible(),
                    seat.isHasPower(),
                    seat.isHasLocker(),
                    seat.getPhysicalCondition(),
                    bookingAvailability,
                    membershipStatus,
                    attendanceStatus,
                    paymentStatus,
                    reservationStatus,
                    visualStatus,
                    membership != null ? membership.getId() : null,
                    (!sanitizeForMember && activeAlloc != null) ? activeAlloc.getMemberId() : null,
                    memberCode,
                    memberName,
                    memberPhone,
                    memberEmail,
                    plan != null ? plan.getName() : null,
                    shift != null ? shift.getName() : null,
                    membership != null ? membership.getStartAt() : null,
                    membership != null ? membership.getEndAt() : null,
                    outstanding,
                    nextDue,
                    att != null ? att.getCheckInAt() : null
            ));
        }

        FloorPlan activePlan = readingRoomId != null ? floorPlanRepository.findByReadingRoomId(readingRoomId).orElse(null) : null;
        FloorPlanVersion publishedVersion = activePlan != null && activePlan.getActivePublishedVersionId() != null
                ? versionRepository.findById(activePlan.getActivePublishedVersionId()).orElse(null)
                : null;

        Map<String, Object> result = new HashMap<>();
        result.put("seats", views);
        result.put("publishedVersion", publishedVersion);
        result.put("branchEventVersion", resolvedBranchId != null ? realtimePublisher.currentBranchVersion(resolvedBranchId) : 0L);
        return result;
    }

    private String resolveVisualStatus(String condition, String availability, String membershipStatus,
                                       String attendanceStatus, String paymentStatus, String reservationStatus,
                                       SeatMembership membership) {
        if ("CLOSED".equals(condition)) return "CLOSED";
        if ("MAINTENANCE".equals(condition)) return "MAINTENANCE";
        if ("OVERDUE".equals(paymentStatus)) return "PAYMENT_OVERDUE";
        if ("CHECKED_IN".equals(attendanceStatus)) return "OCCUPIED";
        if (membership != null && ("EXPIRING_SOON".equals(membershipStatus)
                || membership.getEndAt().isBefore(Instant.now().plus(7, ChronoUnit.DAYS)))) {
            return "EXPIRING_SOON";
        }
        if ("ASSIGNED".equals(availability)) return "ASSIGNED";
        if ("RESERVED".equals(availability) || !"NONE".equals(reservationStatus)) return "RESERVED";
        return "AVAILABLE";
    }

    private void assertSeatSafeToDelete(Seat seat) {
        List<SeatMembership> activeMemberships = seatMembershipRepository.findBySeatIdAndStatusIn(
                seat.getId(), List.of("PENDING", "ACTIVE", "EXPIRING_SOON", "FROZEN"));
        if (!activeMemberships.isEmpty()) {
            throw new ConflictException("SEAT_HAS_MEMBERSHIP", "Cannot remove seat " + seat.getSeatNumber() + " with active memberships");
        }
        List<SeatAllocation> activeAllocations = allocationRepository.findBySeatIdAndStatus(seat.getId(), "ACTIVE");
        if (!activeAllocations.isEmpty()) {
            throw new ConflictException("SEAT_HAS_ALLOCATION", "Cannot remove seat " + seat.getSeatNumber() + " with active allocations");
        }
        List<SeatReservation> activeRes = reservationRepository.findBySeatIdAndStatusIn(
                seat.getId(), List.of("HOLD", "CONFIRMED"));
        if (!activeRes.isEmpty()) {
            throw new ConflictException("SEAT_HAS_RESERVATION", "Cannot remove seat " + seat.getSeatNumber() + " with active reservations");
        }
    }

    public Branch requireRoomBranch(UUID readingRoomId) {
        ReadingRoom room = roomRepository.findById(readingRoomId)
                .orElseThrow(() -> new ResourceNotFoundException("Reading room not found"));
        Floor floor = floorRepository.findById(room.getFloorId())
                .orElseThrow(() -> new ResourceNotFoundException("Floor not found"));
        Building building = buildingRepository.findById(floor.getBuildingId())
                .orElseThrow(() -> new ResourceNotFoundException("Building not found"));
        SecurityUtils.assertInstitutionAccess(building.getInstitutionId());
        return requireBranch(building.getBranchId());
    }

    private Branch requireBranch(UUID branchId) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new ResourceNotFoundException("Branch not found"));
        SecurityUtils.assertInstitutionAccess(branch.getInstitutionId());
        return branch;
    }

    private double toDouble(Object v, double fallback) {
        if (v instanceof Number n) return n.doubleValue();
        if (v instanceof String s && !s.isBlank()) {
            try { return Double.parseDouble(s); } catch (NumberFormatException ignored) {}
        }
        return fallback;
    }
}
