package com.libraryos.reservation.service;

import com.libraryos.catalog.domain.BookEdition;
import com.libraryos.catalog.domain.BookTitle;
import com.libraryos.catalog.repository.BookEditionRepository;
import com.libraryos.catalog.repository.BookTitleRepository;
import com.libraryos.circulation.domain.BorrowingPolicy;
import com.libraryos.circulation.repository.BorrowingPolicyRepository;
import com.libraryos.iam.repository.UserRepository;
import com.libraryos.inventory.domain.BookCopy;
import com.libraryos.inventory.repository.BookCopyRepository;
import com.libraryos.inventory.repository.CopyStateHistoryRepository;
import com.libraryos.membership.domain.Member;
import com.libraryos.membership.repository.MemberRepository;
import com.libraryos.reservation.domain.Reservation;
import com.libraryos.reservation.domain.ReservationAllocation;
import com.libraryos.reservation.repository.ReservationAllocationRepository;
import com.libraryos.reservation.repository.ReservationRepository;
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
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReservationServiceUnitTest {

    @Mock private ReservationRepository reservationRepository;
    @Mock private ReservationAllocationRepository allocationRepository;
    @Mock private BookCopyRepository copyRepository;
    @Mock private CopyStateHistoryRepository copyHistoryRepository;
    @Mock private BookEditionRepository editionRepository;
    @Mock private BookTitleRepository titleRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private UserRepository userRepository;
    @Mock private BorrowingPolicyRepository policyRepository;
    @Mock private OutboxPort outboxPort;
    @Mock private AuditService auditService;

    private ReservationService service;
    private UUID instId;
    private UUID branchId;
    private UUID userId;
    private UUID memberId;
    private UUID titleId;

    @BeforeEach
    void setUp() {
        service = new ReservationService(
                reservationRepository, allocationRepository, copyRepository, copyHistoryRepository,
                editionRepository, titleRepository, memberRepository, userRepository,
                policyRepository, outboxPort, auditService
        );
        instId = UUID.randomUUID();
        branchId = UUID.randomUUID();
        userId = UUID.randomUUID();
        memberId = UUID.randomUUID();
        titleId = UUID.randomUUID();

        UserPrincipal student = new UserPrincipal(userId, instId, branchId, "stu@libraryos.local",
                "Student", "h", true, 0, Set.of("STUDENT"), Set.of("RESERVATION_WRITE", "RESERVATION_READ"));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(student, null, student.getAuthorities()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void blocksDuplicateOpenReservationForSameTitleAndBranch() {
        Member m = new Member();
        ReflectionTestUtils.setField(m, "id", memberId);
        m.setUserId(userId);
        m.setInstitutionId(instId);
        m.setBranchId(branchId);
        m.setStatus("ACTIVE");

        BookTitle bt = new BookTitle();
        ReflectionTestUtils.setField(bt, "id", titleId);
        bt.setInstitutionId(instId);
        bt.setTitle("DDIA");

        when(memberRepository.findByUserId(userId)).thenReturn(Optional.of(m));
        when(titleRepository.findById(titleId)).thenReturn(Optional.of(bt));
        when(reservationRepository.existsByTitleIdAndBranchIdAndMemberIdAndStatusIn(
                titleId, branchId, memberId, List.of("WAITING", "ALLOCATED"))).thenReturn(true);

        assertThatThrownBy(() -> service.placeReservation(titleId, branchId, null))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already has an active reservation");
    }

    @Test
    void allocatesReturnedCopyToFirstWaitingMemberInFifoQueue() {
        UUID copyId = UUID.randomUUID();
        BookCopy copy = new BookCopy();
        ReflectionTestUtils.setField(copy, "id", copyId);
        copy.setAccessionNumber("ACC-099");
        copy.setStatus("ISSUED");

        Reservation r1 = new Reservation();
        ReflectionTestUtils.setField(r1, "id", UUID.randomUUID());
        r1.setInstitutionId(instId);
        r1.setBranchId(branchId);
        r1.setTitleId(titleId);
        r1.setMemberId(memberId);
        r1.setStatus("WAITING");

        Member m = new Member();
        ReflectionTestUtils.setField(m, "id", memberId);
        m.setUserId(userId);
        m.setMemberType("STUDENT");

        when(reservationRepository.findWaitingQueueForUpdate(titleId, branchId)).thenReturn(List.of(r1));
        when(titleRepository.findById(titleId)).thenReturn(Optional.of(new BookTitle()));
        when(memberRepository.findById(memberId)).thenReturn(Optional.of(m));
        when(policyRepository.findByInstitutionIdAndMemberTypeAndResourceType(instId, "STUDENT", "BOOK"))
                .thenReturn(Optional.of(new BorrowingPolicy()));
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        boolean allocated = service.allocateNextInQueue(titleId, branchId, copy);
        assertThat(allocated).isTrue();
        assertThat(r1.getStatus()).isEqualTo("ALLOCATED");
        assertThat(copy.getStatus()).isEqualTo("RESERVED");
        verify(allocationRepository).save(any(ReservationAllocation.class));
    }

    @Test
    void expiresAllocationAndReleasesCopyWhenNoNextWaiter() {
        UUID copyId = UUID.randomUUID();
        UUID resId = UUID.randomUUID();

        Reservation expired = new Reservation();
        ReflectionTestUtils.setField(expired, "id", resId);
        expired.setInstitutionId(instId);
        expired.setBranchId(branchId);
        expired.setTitleId(titleId);
        expired.setMemberId(memberId);
        expired.setStatus("ALLOCATED");
        expired.setExpiresAt(Instant.now().minusSeconds(60));

        ReservationAllocation alloc = new ReservationAllocation();
        alloc.setReservationId(resId);
        alloc.setCopyId(copyId);

        BookCopy copy = new BookCopy();
        ReflectionTestUtils.setField(copy, "id", copyId);
        copy.setStatus("RESERVED");

        when(reservationRepository.findByStatusAndExpiresAtBefore(eq("ALLOCATED"), any())).thenReturn(List.of(expired));
        when(allocationRepository.findByReservationId(resId)).thenReturn(Optional.of(alloc));
        when(copyRepository.findByIdForUpdate(copyId)).thenReturn(Optional.of(copy));
        when(reservationRepository.findWaitingQueueForUpdate(titleId, branchId)).thenReturn(List.of());
        when(memberRepository.findById(memberId)).thenReturn(Optional.empty());
        when(titleRepository.findById(titleId)).thenReturn(Optional.empty());

        service.expireOverdueAllocations();

        assertThat(expired.getStatus()).isEqualTo("EXPIRED");
        assertThat(copy.getStatus()).isEqualTo("AVAILABLE");
        assertThat(alloc.getReleasedAt()).isNotNull();
    }
}
