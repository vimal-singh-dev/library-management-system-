package com.libraryos.seating.controller;

import com.libraryos.seating.domain.*;
import com.libraryos.seating.dto.SeatingDtos.*;
import com.libraryos.seating.service.FloorPlanService;
import com.libraryos.seating.service.SeatAllocationEngine;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class SeatingSpaceController {

    private final FloorPlanService floorPlanService;
    private final SeatAllocationEngine allocationEngine;

    public SeatingSpaceController(FloorPlanService floorPlanService, SeatAllocationEngine allocationEngine) {
        this.floorPlanService = floorPlanService;
        this.allocationEngine = allocationEngine;
    }

    @GetMapping("/buildings")
    public List<Building> listBuildings(@RequestParam(required = false) UUID branchId) {
        return floorPlanService.listBuildings(branchId);
    }

    @PostMapping("/buildings")
    @PreAuthorize("hasAuthority('FLOOR_PLAN_DESIGN')")
    public Building createBuilding(@Valid @RequestBody CreateBuildingRequest req) {
        return floorPlanService.createBuilding(req);
    }

    @GetMapping("/floors")
    public List<Floor> listFloors(@RequestParam UUID buildingId) {
        return floorPlanService.listFloors(buildingId);
    }

    @PostMapping("/floors")
    @PreAuthorize("hasAuthority('FLOOR_PLAN_DESIGN')")
    public Floor createFloor(@Valid @RequestBody CreateFloorRequest req) {
        return floorPlanService.createFloor(req);
    }

    @GetMapping("/rooms")
    public List<ReadingRoom> listRooms(@RequestParam UUID floorId) {
        return floorPlanService.listRooms(floorId);
    }

    @PostMapping("/rooms")
    @PreAuthorize("hasAuthority('FLOOR_PLAN_DESIGN')")
    public ReadingRoom createRoom(@Valid @RequestBody CreateRoomRequest req) {
        return floorPlanService.createRoom(req);
    }

    @GetMapping("/zones")
    public List<SeatingZone> listZones(@RequestParam UUID readingRoomId) {
        return floorPlanService.listZones(readingRoomId);
    }

    @PostMapping("/zones")
    @PreAuthorize("hasAuthority('FLOOR_PLAN_DESIGN')")
    public SeatingZone createZone(@Valid @RequestBody CreateZoneRequest req) {
        return floorPlanService.createZone(req);
    }

    @GetMapping("/seat-types")
    public List<SeatType> listSeatTypes() {
        return floorPlanService.listSeatTypes();
    }

    @PostMapping("/seat-types")
    @PreAuthorize("hasAuthority('FLOOR_PLAN_DESIGN')")
    public SeatType createSeatType(@Valid @RequestBody CreateSeatTypeRequest req) {
        return floorPlanService.createSeatType(req);
    }

    @GetMapping("/floor-plans")
    public List<FloorPlan> listFloorPlans(@RequestParam(required = false) UUID branchId) {
        return floorPlanService.listFloorPlans(branchId);
    }

    @GetMapping("/floor-plans/room/{readingRoomId}")
    public Map<String, Object> getRoomFloorPlan(@PathVariable UUID readingRoomId) {
        return floorPlanService.getFloorPlanDetails(readingRoomId);
    }

    @PutMapping("/floor-plans/{floorPlanId}/draft")
    @PreAuthorize("hasAuthority('FLOOR_PLAN_DESIGN')")
    public FloorPlanVersion saveDraft(@PathVariable UUID floorPlanId,
                                      @Valid @RequestBody FloorPlanSaveDraftRequest req) {
        return floorPlanService.saveDraft(floorPlanId, req);
    }

    @PostMapping("/floor-plans/{floorPlanId}/publish")
    @PreAuthorize("hasAuthority('FLOOR_PLAN_DESIGN')")
    public FloorPlanVersion publish(@PathVariable UUID floorPlanId,
                                    @RequestParam(required = false) UUID versionId) {
        return floorPlanService.publishFloorPlan(floorPlanId, versionId);
    }

    @PostMapping("/floor-plans/{floorPlanId}/restore/{versionId}")
    @PreAuthorize("hasAuthority('FLOOR_PLAN_DESIGN')")
    public FloorPlanVersion restoreVersion(@PathVariable UUID floorPlanId, @PathVariable UUID versionId) {
        return floorPlanService.restoreVersionToDraft(floorPlanId, versionId);
    }

    @GetMapping("/seats")
    @PreAuthorize("hasAuthority('SEAT_MANAGE')")
    public Map<String, Object> getLiveDashboard(
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) UUID readingRoomId,
            @RequestParam(required = false) Instant atTime,
            @RequestParam(required = false) UUID shiftId
    ) {
        return floorPlanService.getLiveDashboard(branchId, readingRoomId, atTime, shiftId, false);
    }

    @GetMapping("/seats/availability")
    public Map<String, Object> getMemberSafeAvailability(
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) UUID readingRoomId,
            @RequestParam(required = false) Instant atTime,
            @RequestParam(required = false) UUID shiftId
    ) {
        return floorPlanService.getLiveDashboard(branchId, readingRoomId, atTime, shiftId, true);
    }

    @PostMapping("/seats")
    @PreAuthorize("hasAuthority('FLOOR_PLAN_DESIGN')")
    public Seat createSeat(@Valid @RequestBody CreateSeatRequest req) {
        return floorPlanService.createSeat(req);
    }

    @PostMapping("/seats/bulk")
    @PreAuthorize("hasAuthority('FLOOR_PLAN_DESIGN')")
    public List<Seat> bulkGenerate(@Valid @RequestBody BulkGenerateSeatsRequest req) {
        return floorPlanService.bulkGenerateSeats(req);
    }

    @DeleteMapping("/seats/{seatId}")
    @PreAuthorize("hasAuthority('FLOOR_PLAN_DESIGN')")
    public void removeSeat(@PathVariable UUID seatId) {
        floorPlanService.removeSeat(seatId);
    }

    @PostMapping("/seats/{seatId}/assign")
    @PreAuthorize("hasAuthority('SEAT_MANAGE')")
    public SeatAllocation assignSeat(@PathVariable UUID seatId, @Valid @RequestBody AssignSeatRequest req) {
        return allocationEngine.assignSeat(seatId, req);
    }

    @PostMapping("/seats/{seatId}/release")
    @PreAuthorize("hasAuthority('SEAT_MANAGE')")
    public void releaseSeat(@PathVariable UUID seatId, @RequestParam(required = false) String reason) {
        allocationEngine.releaseSeat(seatId, reason);
    }

    @PostMapping("/seats/transfer")
    @PreAuthorize("hasAuthority('SEAT_MANAGE')")
    public SeatTransferHistory transferSeat(@Valid @RequestBody TransferSeatRequest req) {
        return allocationEngine.transferSeat(req);
    }

    @PostMapping("/seats/swap")
    @PreAuthorize("hasAuthority('SEAT_MANAGE')")
    public List<SeatTransferHistory> swapSeats(@Valid @RequestBody SwapSeatsRequest req) {
        return allocationEngine.swapSeats(req);
    }

    @PostMapping("/seat-maintenance/{seatId}")
    @PreAuthorize("hasAuthority('SEAT_MANAGE')")
    public Seat updateMaintenance(@PathVariable UUID seatId, @Valid @RequestBody MaintenanceRequest req) {
        return floorPlanService.setMaintenance(seatId, req);
    }
}
