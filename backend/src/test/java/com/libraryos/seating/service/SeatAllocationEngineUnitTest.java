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
import com.libraryos.shared.port.OutboxPort;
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

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SeatAllocationEngineUnitTest {

    @Mock private SeatRepository seatRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private ShiftDefinitionRepository shiftRepository;
    @Mock private ShiftOccurrenceRepository shiftOccurrenceRepository;
    @Mock private HolidayRepository holidayRepository;
    @Mock private SeatAllocationRepository allocationRepository;
    @Mock private SeatBookingOccurrenceRepository occurrenceRepository;
    @Mock private SeatReservationRepository reservationRepository;
    @Mock private SeatMembershipRepository seatMembershipRepository;
    @Mock private SeatTransferHistoryRepository transferHistoryRepository;
    @Mock private AuditService auditService;
    @Mock private OutboxPort outboxPort;
    @Mock private SeatingRealtimePublisher realtimePublisher;

    private SeatAllocationEngine engine;
    private UUID instId;
    private UUID branchId;

    @BeforeEach
    void setUp() {
        engine = new SeatAllocationEngine(
                seatRepository, memberRepository, shiftRepository, shiftOccurrenceRepository,
                holidayRepository, allocationRepository, occurrenceRepository, reservationRepository,
                seatMembershipRepository, transferHistoryRepository, auditService, outboxPort, realtimePublisher
        );
        instId = UUID.randomUUID();
        branchId = UUID.randomUUID();
        UserPrincipal p = new UserPrincipal(
                UUID.randomUUID(), instId, branchId, "lib@libraryos.local", "Librarian", "hash",
                true, 0, Set.of("LIBRARIAN"), Set.of("SEAT_MANAGE")
        );
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void buildOccurrenceWindowsHandlesCrossMidnightAndSkipsHolidays() {
        Seat seat = new Seat();
        seat.setInstitutionId(instId);
        seat.setBranchId(branchId);

        ShiftDefinition nightShift = new ShiftDefinition();
        ReflectionTestUtils.setField(nightShift, "id", UUID.randomUUID());
        nightShift.setStartTime(LocalTime.of(22, 0));
        nightShift.setEndTime(LocalTime.of(6, 0));
        nightShift.setCrossesMidnight(true);

        Holiday holiday = new Holiday();
        holiday.setHolidayDate(LocalDate.of(2026, 8, 15));
        when(holidayRepository.findApplicableHolidays(instId, branchId)).thenReturn(List.of(holiday));

        ZoneId zone = ZoneId.of("Asia/Kolkata");
        Instant start = ZonedDateTime.of(2026, 8, 14, 18, 0, 0, 0, zone).toInstant();
        Instant end = ZonedDateTime.of(2026, 8, 17, 10, 0, 0, 0, zone).toInstant();

        List<SeatAllocationEngine.OccurrenceWindow> windows = engine.buildOccurrenceWindows(seat, nightShift, start, end, zone);
        assertThat(windows).hasSize(2); // Aug 14 (22:00-06:00), Aug 16 (22:00-06:00); Aug 15 skipped as holiday; Aug 17 22:00 is after end
        assertThat(windows.stream().map(SeatAllocationEngine.OccurrenceWindow::date))
                .containsExactly(LocalDate.of(2026, 8, 14), LocalDate.of(2026, 8, 16));
        assertThat(windows.get(0).end()).isEqualTo(ZonedDateTime.of(2026, 8, 15, 6, 0, 0, 0, zone).toInstant());
    }

    @Test
    void assignSeatRejectsMaintenanceAndOverlappingOccurrences() {
        UUID seatId = UUID.randomUUID();
        UUID memberId = UUID.randomUUID();
        Seat seat = new Seat();
        ReflectionTestUtils.setField(seat, "id", seatId);
        seat.setInstitutionId(instId);
        seat.setBranchId(branchId);
        seat.setSeatNumber("A05");
        seat.setPhysicalCondition("MAINTENANCE");
        when(seatRepository.findByIdForUpdate(seatId)).thenReturn(Optional.of(seat));

        Instant now = Instant.now();
        assertThatThrownBy(() -> engine.assignSeat(seatId, new AssignSeatRequest(memberId, null, null, "DAILY", now, now.plusSeconds(3600))))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("maintenance");

        seat.setPhysicalCondition("GOOD");
        Member m = new Member();
        ReflectionTestUtils.setField(m, "id", memberId);
        m.setInstitutionId(instId);
        m.setStatus("ACTIVE");
        when(memberRepository.findById(memberId)).thenReturn(Optional.of(m));
        when(occurrenceRepository.findOverlappingOccurrences(eq(seatId), any(), any()))
                .thenReturn(List.of(new SeatBookingOccurrence()));

        assertThatThrownBy(() -> engine.assignSeat(seatId, new AssignSeatRequest(memberId, null, null, "DAILY", now, now.plusSeconds(3600))))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already booked");
    }

    @Test
    void atomicSwapSwapsSeatsAndRecordsTwoAuditRows() {
        UUID m1Id = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID m2Id = UUID.fromString("00000000-0000-0000-0000-000000000002");
        UUID s1Id = UUID.fromString("00000000-0000-0000-0000-000000000011");
        UUID s2Id = UUID.fromString("00000000-0000-0000-0000-000000000012");
        UUID mem1 = UUID.randomUUID();
        UUID mem2 = UUID.randomUUID();

        Seat s1 = new Seat();
        ReflectionTestUtils.setField(s1, "id", s1Id);
        s1.setInstitutionId(instId);
        s1.setBranchId(branchId);
        s1.setSeatNumber("A01");

        Seat s2 = new Seat();
        ReflectionTestUtils.setField(s2, "id", s2Id);
        s2.setInstitutionId(instId);
        s2.setBranchId(branchId);
        s2.setSeatNumber("A02");

        Instant now = Instant.now();
        SeatMembership ms1 = new SeatMembership();
        ReflectionTestUtils.setField(ms1, "id", m1Id);
        ms1.setInstitutionId(instId);
        ms1.setBranchId(branchId);
        ms1.setMemberId(mem1);
        ms1.setSeatId(s1Id);
        ms1.setStartAt(now.minusSeconds(3600));
        ms1.setEndAt(now.plusSeconds(86400));

        SeatMembership ms2 = new SeatMembership();
        ReflectionTestUtils.setField(ms2, "id", m2Id);
        ms2.setInstitutionId(instId);
        ms2.setBranchId(branchId);
        ms2.setMemberId(mem2);
        ms2.setSeatId(s2Id);
        ms2.setStartAt(now.minusSeconds(3600));
        ms2.setEndAt(now.plusSeconds(86400));

        Member mb1 = new Member();
        ReflectionTestUtils.setField(mb1, "id", mem1);
        mb1.setInstitutionId(instId);
        mb1.setStatus("ACTIVE");
        Member mb2 = new Member();
        ReflectionTestUtils.setField(mb2, "id", mem2);
        mb2.setInstitutionId(instId);
        mb2.setStatus("ACTIVE");

        when(seatMembershipRepository.findByIdForUpdate(m1Id)).thenReturn(Optional.of(ms1));
        when(seatMembershipRepository.findByIdForUpdate(m2Id)).thenReturn(Optional.of(ms2));
        when(seatMembershipRepository.findById(m1Id)).thenReturn(Optional.of(ms1));
        when(seatMembershipRepository.findById(m2Id)).thenReturn(Optional.of(ms2));
        when(seatRepository.findByIdForUpdate(s1Id)).thenReturn(Optional.of(s1));
        when(seatRepository.findByIdForUpdate(s2Id)).thenReturn(Optional.of(s2));
        when(memberRepository.findById(mem1)).thenReturn(Optional.of(mb1));
        when(memberRepository.findById(mem2)).thenReturn(Optional.of(mb2));
        when(allocationRepository.save(any())).thenAnswer(inv -> {
            SeatAllocation a = inv.getArgument(0);
            ReflectionTestUtils.setField(a, "id", UUID.randomUUID());
            return a;
        });
        when(transferHistoryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        List<SeatTransferHistory> history = engine.swapSeats(new SwapSeatsRequest(m1Id, m2Id, "Study partner swap"));
        assertThat(history).hasSize(2);
        assertThat(ms1.getSeatId()).isEqualTo(s2Id);
        assertThat(ms2.getSeatId()).isEqualTo(s1Id);
        verify(transferHistoryRepository, times(2)).save(any());
    }
}
