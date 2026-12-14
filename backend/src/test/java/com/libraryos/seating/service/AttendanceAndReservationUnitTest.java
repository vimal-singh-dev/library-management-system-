package com.libraryos.seating.service;

import com.libraryos.membership.domain.Member;
import com.libraryos.membership.repository.MemberRepository;
import com.libraryos.seating.domain.*;
import com.libraryos.seating.dto.SeatingDtos.*;
import com.libraryos.seating.realtime.SeatingRealtimePublisher;
import com.libraryos.seating.repository.*;
import com.libraryos.shared.audit.AuditService;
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

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AttendanceAndReservationUnitTest {

    @Mock private SeatRepository seatRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private SeatMembershipRepository seatMembershipRepository;
    @Mock private SeatBookingOccurrenceRepository occurrenceRepository;
    @Mock private SeatReservationRepository reservationRepository;
    @Mock private BookingHoldRepository holdRepository;
    @Mock private SeatWaitingListRepository waitingListRepository;
    @Mock private MembershipCardRepository cardRepository;
    @Mock private MembershipCardService cardService;
    @Mock private AttendanceSessionRepository attendanceRepository;
    @Mock private AttendanceCorrectionRepository correctionRepository;
    @Mock private AuditService auditService;
    @Mock private OutboxPort outboxPort;
    @Mock private SeatingRealtimePublisher realtimePublisher;

    private AttendanceAndReservationService service;
    private UUID instId;
    private UUID branchId;

    @BeforeEach
    void setUp() {
        service = new AttendanceAndReservationService(
                seatRepository, memberRepository, seatMembershipRepository,
                occurrenceRepository, reservationRepository, holdRepository,
                waitingListRepository, cardRepository, cardService,
                attendanceRepository, correctionRepository, auditService,
                outboxPort, realtimePublisher
        );
        instId = UUID.randomUUID();
        branchId = UUID.randomUUID();
        UserPrincipal p = new UserPrincipal(
                UUID.randomUUID(), instId, branchId, "lib@libraryos.local", "Librarian", "hash",
                true, 0, Set.of("LIBRARIAN"), Set.of("ATTENDANCE_MANAGE", "SEAT_MANAGE")
        );
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void checkInPreventsDuplicateActiveSessionAndCheckOutRequiresActiveSession() {
        UUID memberId = UUID.randomUUID();
        Member m = new Member();
        ReflectionTestUtils.setField(m, "id", memberId);
        m.setInstitutionId(instId);
        m.setBranchId(branchId);
        m.setStatus("ACTIVE");
        when(memberRepository.findById(memberId)).thenReturn(Optional.of(m));
        when(attendanceRepository.findFirstByMemberIdAndStatus(memberId, "ACTIVE"))
                .thenReturn(Optional.of(new AttendanceSession()));

        assertThatThrownBy(() -> service.checkIn(new CheckInRequest(branchId, null, null, memberId, null, "MANUAL", false, null, null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("active check-in session");

        when(attendanceRepository.findFirstByMemberIdAndStatus(memberId, "ACTIVE")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.checkOut(new CheckOutRequest(null, memberId, null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("No active attendance session");
    }

    @Test
    void correctAttendanceUpdatesDurationAndStoresAuditCorrection() {
        UUID sessionId = UUID.randomUUID();
        Instant origIn = Instant.now().minus(120, ChronoUnit.MINUTES);
        AttendanceSession session = new AttendanceSession();
        ReflectionTestUtils.setField(session, "id", sessionId);
        session.setInstitutionId(instId);
        session.setBranchId(branchId);
        session.setCheckInAt(origIn);
        session.setStatus("ACTIVE");

        when(attendanceRepository.findById(sessionId)).thenReturn(Optional.of(session));
        when(attendanceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Instant fixedOut = origIn.plus(90, ChronoUnit.MINUTES);
        AttendanceSession updated = service.correctAttendance(sessionId, new AttendanceCorrectionRequest(origIn, fixedOut, "Forgot to scan out"));
        assertThat(updated.getStatus()).isEqualTo("CHECKED_OUT");
        assertThat(updated.getDurationMinutes()).isEqualTo(90);
        verify(correctionRepository).save(any(AttendanceCorrection.class));
    }

    @Test
    void expireBookingHoldsTransitionsExpiredHoldToExpiredAndBroadcasts() {
        SeatReservation holdRes = new SeatReservation();
        ReflectionTestUtils.setField(holdRes, "id", UUID.randomUUID());
        holdRes.setBranchId(branchId);
        holdRes.setSeatId(UUID.randomUUID());
        holdRes.setStatus("HOLD");
        when(reservationRepository.findExpiredHolds(any())).thenReturn(List.of(holdRes));
        when(holdRepository.findByReservationId(holdRes.getId())).thenReturn(Optional.of(new BookingHold()));

        service.expireBookingHolds();
        assertThat(holdRes.getStatus()).isEqualTo("EXPIRED");
        verify(realtimePublisher).publishBranchEvent(eq(branchId), eq("RESERVATION_EXPIRED"), eq(holdRes.getSeatId()), isNull(), eq("AVAILABLE"));
    }
}
