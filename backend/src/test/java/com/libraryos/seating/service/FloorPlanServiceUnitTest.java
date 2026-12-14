package com.libraryos.seating.service;

import com.libraryos.iam.domain.Branch;
import com.libraryos.iam.repository.BranchRepository;
import com.libraryos.iam.repository.UserRepository;
import com.libraryos.membership.repository.MemberRepository;
import com.libraryos.seating.domain.*;
import com.libraryos.seating.dto.SeatingDtos.*;
import com.libraryos.seating.realtime.SeatingRealtimePublisher;
import com.libraryos.seating.repository.*;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.exception.ConflictException;
import com.libraryos.shared.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FloorPlanServiceUnitTest {

    @Mock private BuildingRepository buildingRepository;
    @Mock private FloorRepository floorRepository;
    @Mock private ReadingRoomRepository roomRepository;
    @Mock private SeatingZoneRepository zoneRepository;
    @Mock private FloorPlanRepository floorPlanRepository;
    @Mock private FloorPlanVersionRepository versionRepository;
    @Mock private FloorPlanObjectRepository objectRepository;
    @Mock private SeatTypeRepository seatTypeRepository;
    @Mock private SeatRepository seatRepository;
    @Mock private ShiftDefinitionRepository shiftRepository;
    @Mock private MembershipPlanRepository planRepository;
    @Mock private SeatMembershipRepository seatMembershipRepository;
    @Mock private SeatAllocationRepository allocationRepository;
    @Mock private SeatBookingOccurrenceRepository occurrenceRepository;
    @Mock private SeatReservationRepository reservationRepository;
    @Mock private MembershipInvoiceRepository invoiceRepository;
    @Mock private AttendanceSessionRepository attendanceRepository;
    @Mock private SeatMaintenanceRecordRepository maintenanceRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuditService auditService;
    @Mock private SeatingRealtimePublisher realtimePublisher;

    private FloorPlanService service;
    private UUID instId;
    private UUID branchId;
    private UUID roomId;

    @BeforeEach
    void setUp() {
        service = new FloorPlanService(
                buildingRepository, floorRepository, roomRepository, zoneRepository,
                floorPlanRepository, versionRepository, objectRepository, seatTypeRepository,
                seatRepository, shiftRepository, planRepository, seatMembershipRepository,
                allocationRepository, occurrenceRepository, reservationRepository,
                invoiceRepository, attendanceRepository, maintenanceRepository,
                branchRepository, memberRepository, userRepository, auditService, realtimePublisher
        );
        instId = UUID.randomUUID();
        branchId = UUID.randomUUID();
        roomId = UUID.randomUUID();
        UserPrincipal p = new UserPrincipal(
                UUID.randomUUID(), instId, branchId, "lib@libraryos.local", "Librarian", "hash",
                true, 0, Set.of("LIBRARIAN"), Set.of("FLOOR_PLAN_DESIGN", "SEAT_MANAGE")
        );
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void removeSeatBlocksWhenActiveMembershipOrAllocationOrReservationExists() {
        UUID seatId = UUID.randomUUID();
        Seat seat = new Seat();
        ReflectionTestUtils.setField(seat, "id", seatId);
        seat.setInstitutionId(instId);
        seat.setBranchId(branchId);
        seat.setReadingRoomId(roomId);
        seat.setSeatNumber("A01");
        when(seatRepository.findByIdForUpdate(seatId)).thenReturn(Optional.of(seat));

        when(seatMembershipRepository.findBySeatIdAndStatusIn(eq(seatId), any()))
                .thenReturn(List.of(new SeatMembership()));
        assertThatThrownBy(() -> service.removeSeat(seatId))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("active memberships");

        when(seatMembershipRepository.findBySeatIdAndStatusIn(eq(seatId), any())).thenReturn(List.of());
        when(allocationRepository.findBySeatIdAndStatus(seatId, "ACTIVE")).thenReturn(List.of(new SeatAllocation()));
        assertThatThrownBy(() -> service.removeSeat(seatId))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("active allocations");

        when(allocationRepository.findBySeatIdAndStatus(seatId, "ACTIVE")).thenReturn(List.of());
        when(reservationRepository.findBySeatIdAndStatusIn(eq(seatId), any())).thenReturn(List.of(new SeatReservation()));
        assertThatThrownBy(() -> service.removeSeat(seatId))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("active reservations");

        when(reservationRepository.findBySeatIdAndStatusIn(eq(seatId), any())).thenReturn(List.of());
        service.removeSeat(seatId);
        assertThat(seat.isActive()).isFalse();
        verify(seatRepository).save(seat);
    }

    @Test
    void publishFloorPlanRejectsDuplicateSeatNumbers() {
        UUID fpId = UUID.randomUUID();
        UUID verId = UUID.randomUUID();
        FloorPlan fp = new FloorPlan();
        ReflectionTestUtils.setField(fp, "id", fpId);
        fp.setInstitutionId(instId);
        fp.setBranchId(branchId);
        fp.setReadingRoomId(roomId);

        FloorPlanVersion draft = new FloorPlanVersion();
        ReflectionTestUtils.setField(draft, "id", verId);
        draft.setFloorPlanId(fpId);
        draft.setVersionNumber(2);
        draft.setLayoutJson(List.of(
                Map.of("objectKey", "s1", "objectType", "SEAT", "seatNumber", "A01", "xPos", 40, "yPos", 40, "width", 60, "height", 40),
                Map.of("objectKey", "s2", "objectType", "SEAT", "seatNumber", "a01", "xPos", 120, "yPos", 40, "width", 60, "height", 40)
        ));

        when(floorPlanRepository.findById(fpId)).thenReturn(Optional.of(fp));
        when(versionRepository.findById(verId)).thenReturn(Optional.of(draft));

        assertThatThrownBy(() -> service.publishFloorPlan(fpId, verId))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Duplicate seat number");
    }

    @Test
    @SuppressWarnings("unchecked")
    void memberSafeDashboardStripsAllOtherMemberPii() {
        Branch branch = new Branch();
        ReflectionTestUtils.setField(branch, "id", branchId);
        branch.setInstitutionId(instId);
        when(branchRepository.findById(branchId)).thenReturn(Optional.of(branch));

        Seat seat = new Seat();
        ReflectionTestUtils.setField(seat, "id", UUID.randomUUID());
        seat.setInstitutionId(instId);
        seat.setBranchId(branchId);
        seat.setReadingRoomId(roomId);
        seat.setSeatNumber("A02");
        when(seatRepository.findByBranchIdAndIsActiveTrueOrderBySeatNumberAsc(branchId)).thenReturn(List.of(seat));

        SeatAllocation alloc = new SeatAllocation();
        alloc.setSeatId(seat.getId());
        alloc.setMemberId(UUID.randomUUID());
        UUID smId = UUID.randomUUID();
        alloc.setSeatMembershipId(smId);
        when(allocationRepository.findOverlappingActive(eq(seat.getId()), any(), any())).thenReturn(List.of(alloc));

        SeatMembership sm = new SeatMembership();
        ReflectionTestUtils.setField(sm, "id", smId);
        sm.setStatus("ACTIVE");
        sm.setEndAt(Instant.now().plus(20, ChronoUnit.DAYS));
        when(seatMembershipRepository.findById(smId)).thenReturn(Optional.of(sm));

        Map<String, Object> result = service.getLiveDashboard(branchId, null, Instant.now(), null, true);
        List<LiveSeatView> views = (List<LiveSeatView>) result.get("seats");
        assertThat(views).hasSize(1);
        LiveSeatView view = views.get(0);
        assertThat(view.visualStatus()).isEqualTo("ASSIGNED");
        assertThat(view.assignedMemberId()).isNull();
        assertThat(view.memberName()).isNull();
        assertThat(view.memberPhone()).isNull();
        assertThat(view.memberEmail()).isNull();
    }
}
