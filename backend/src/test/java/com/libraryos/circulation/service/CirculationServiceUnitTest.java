package com.libraryos.circulation.service;

import com.libraryos.catalog.domain.BookEdition;
import com.libraryos.catalog.domain.BookTitle;
import com.libraryos.catalog.repository.BookEditionRepository;
import com.libraryos.catalog.repository.BookTitleRepository;
import com.libraryos.circulation.domain.BorrowingPolicy;
import com.libraryos.circulation.domain.Loan;
import com.libraryos.circulation.repository.*;
import com.libraryos.finance.repository.FineRepository;
import com.libraryos.finance.service.FinanceService;
import com.libraryos.iam.domain.Institution;
import com.libraryos.iam.repository.InstitutionRepository;
import com.libraryos.iam.repository.UserRepository;
import com.libraryos.inventory.domain.BookCopy;
import com.libraryos.inventory.repository.BookCopyRepository;
import com.libraryos.inventory.repository.CopyStateHistoryRepository;
import com.libraryos.membership.domain.Member;
import com.libraryos.membership.domain.Membership;
import com.libraryos.membership.repository.MemberRepository;
import com.libraryos.membership.repository.MembershipRepository;
import com.libraryos.reservation.repository.ReservationAllocationRepository;
import com.libraryos.reservation.repository.ReservationRepository;
import com.libraryos.reservation.service.ReservationService;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.exception.ConflictException;
import com.libraryos.shared.exception.ForbiddenOperationException;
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
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CirculationServiceUnitTest {

    @Mock private LoanRepository loanRepository;
    @Mock private LoanRenewalRepository renewalRepository;
    @Mock private BorrowingPolicyRepository policyRepository;
    @Mock private HolidayRepository holidayRepository;
    @Mock private BookCopyRepository copyRepository;
    @Mock private CopyStateHistoryRepository copyHistoryRepository;
    @Mock private BookEditionRepository editionRepository;
    @Mock private BookTitleRepository titleRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private MembershipRepository membershipRepository;
    @Mock private UserRepository userRepository;
    @Mock private InstitutionRepository institutionRepository;
    @Mock private FineRepository fineRepository;
    @Mock private ReservationRepository reservationRepository;
    @Mock private ReservationAllocationRepository allocationRepository;
    @Mock private FinanceService financeService;
    @Mock private ReservationService reservationService;
    @Mock private OutboxPort outboxPort;
    @Mock private AuditService auditService;

    private CirculationService service;
    private UUID instId;
    private UUID branchId;
    private UUID librarianId;
    private UUID memberId;
    private UUID copyId;
    private UUID editionId;
    private UUID titleId;

    @BeforeEach
    void setUp() {
        service = new CirculationService(
                loanRepository, renewalRepository, policyRepository, holidayRepository,
                copyRepository, copyHistoryRepository, editionRepository, titleRepository,
                memberRepository, membershipRepository, userRepository, institutionRepository,
                fineRepository, reservationRepository, allocationRepository,
                new DueDateCalculator(), financeService, reservationService, outboxPort, auditService
        );
        instId = UUID.randomUUID();
        branchId = UUID.randomUUID();
        librarianId = UUID.randomUUID();
        memberId = UUID.randomUUID();
        copyId = UUID.randomUUID();
        editionId = UUID.randomUUID();
        titleId = UUID.randomUUID();

        setPrincipal(librarianId, Set.of("LIBRARIAN"), Set.of("CIRCULATION_ISSUE", "CIRCULATION_RETURN"));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void setPrincipal(UUID uid, Set<String> roles, Set<String> perms) {
        UserPrincipal p = new UserPrincipal(uid, instId, branchId, "lib@libraryos.local", "Librarian", "hash", true, 0, roles, perms);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    private BookCopy availableCopy() {
        BookCopy c = new BookCopy();
        ReflectionTestUtils.setField(c, "id", copyId);
        c.setInstitutionId(instId);
        c.setBranchId(branchId);
        c.setEditionId(editionId);
        c.setAccessionNumber("ACC-001");
        c.setStatus("AVAILABLE");
        c.setPhysicalCondition("GOOD");
        return c;
    }

    private Member activeMember() {
        Member m = new Member();
        ReflectionTestUtils.setField(m, "id", memberId);
        m.setUserId(UUID.randomUUID());
        m.setInstitutionId(instId);
        m.setBranchId(branchId);
        m.setMemberCode("STU-1");
        m.setMemberType("STUDENT");
        m.setStatus("ACTIVE");
        return m;
    }

    @Test
    void blocksIssueToSuspendedMember() {
        BookCopy copy = availableCopy();
        Member suspended = activeMember();
        suspended.setStatus("SUSPENDED");

        when(copyRepository.findByCodeForUpdate(instId, "ACC-001")).thenReturn(Optional.of(copy));
        when(memberRepository.findById(memberId)).thenReturn(Optional.of(suspended));

        assertThatThrownBy(() -> service.issueBook("ACC-001", memberId, null))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("SUSPENDED");
    }

    @Test
    void blocksIssueWhenBorrowingLimitReached() {
        BookCopy copy = availableCopy();
        Member member = activeMember();
        BookEdition ed = new BookEdition();
        ed.setTitleId(titleId);
        BookTitle bt = new BookTitle();
        ReflectionTestUtils.setField(bt, "id", titleId);
        bt.setResourceType("BOOK");

        BorrowingPolicy pol = new BorrowingPolicy();
        pol.setMaxLoans(2);

        when(copyRepository.findByCodeForUpdate(instId, "ACC-001")).thenReturn(Optional.of(copy));
        when(memberRepository.findById(memberId)).thenReturn(Optional.of(member));
        when(membershipRepository.findFirstByMemberIdAndStatusOrderByEndDateDesc(memberId, "ACTIVE")).thenReturn(Optional.empty());
        when(editionRepository.findById(editionId)).thenReturn(Optional.of(ed));
        when(titleRepository.findById(titleId)).thenReturn(Optional.of(bt));
        when(policyRepository.findByInstitutionIdAndMemberTypeAndResourceType(instId, "STUDENT", "BOOK")).thenReturn(Optional.of(pol));
        when(loanRepository.countByMemberIdAndStatusIn(memberId, List.of("ACTIVE", "OVERDUE"))).thenReturn(2L);

        assertThatThrownBy(() -> service.issueBook("ACC-001", memberId, null))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("maximum borrowing limit");
    }

    @Test
    void blocksDuplicateReturnWhenNoActiveLoanExists() {
        BookCopy copy = availableCopy();
        when(copyRepository.findByCodeForUpdate(instId, "ACC-001")).thenReturn(Optional.of(copy));
        when(loanRepository.findActiveByCopyIdForUpdate(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.returnBook("ACC-001", "GOOD", null))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("No active loan");
    }

    @Test
    void blocksRenewalWhenWaitingReservationExists() {
        UUID loanId = UUID.randomUUID();
        Loan loan = new Loan();
        ReflectionTestUtils.setField(loan, "id", loanId);
        loan.setInstitutionId(instId);
        loan.setBranchId(branchId);
        loan.setCopyId(copyId);
        loan.setMemberId(memberId);
        loan.setStatus("ACTIVE");
        loan.setRenewalCount(0);
        loan.setDueAt(Instant.now().plusSeconds(86400));

        Member member = activeMember();
        BookCopy copy = availableCopy();
        BookEdition ed = new BookEdition();
        ed.setTitleId(titleId);
        BookTitle bt = new BookTitle();
        ReflectionTestUtils.setField(bt, "id", titleId);
        bt.setResourceType("BOOK");

        when(loanRepository.findByIdForUpdate(loanId)).thenReturn(Optional.of(loan));
        when(memberRepository.findById(memberId)).thenReturn(Optional.of(member));
        when(membershipRepository.findFirstByMemberIdAndStatusOrderByEndDateDesc(memberId, "ACTIVE")).thenReturn(Optional.empty());
        when(copyRepository.findById(copyId)).thenReturn(Optional.of(copy));
        when(editionRepository.findById(editionId)).thenReturn(Optional.of(ed));
        when(titleRepository.findById(titleId)).thenReturn(Optional.of(bt));
        when(policyRepository.findByInstitutionIdAndMemberTypeAndResourceType(instId, "STUDENT", "BOOK"))
                .thenReturn(Optional.of(new BorrowingPolicy()));
        when(fineRepository.sumOutstandingByMember(memberId)).thenReturn(BigDecimal.ZERO);
        when(reservationRepository.countByTitleIdAndBranchIdAndStatus(titleId, branchId, "WAITING")).thenReturn(1L);

        assertThatThrownBy(() -> service.renewLoan(loanId, "need more time"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("reservation");
    }

    @Test
    void blocksCrossBranchIssuanceByBranchLibrarian() {
        BookCopy otherBranchCopy = availableCopy();
        otherBranchCopy.setBranchId(UUID.randomUUID());

        when(copyRepository.findByCodeForUpdate(instId, "ACC-001")).thenReturn(Optional.of(otherBranchCopy));

        assertThatThrownBy(() -> service.issueBook("ACC-001", memberId, null))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void blocksRenewalByExpiredMembership() {
        UUID loanId = UUID.randomUUID();
        Loan loan = new Loan();
        ReflectionTestUtils.setField(loan, "id", loanId);
        loan.setInstitutionId(instId);
        loan.setBranchId(branchId);
        loan.setCopyId(copyId);
        loan.setMemberId(memberId);
        loan.setStatus("ACTIVE");

        Member member = activeMember();
        Membership expired = new Membership();
        expired.setEndDate(LocalDate.now().minusDays(1));

        when(loanRepository.findByIdForUpdate(loanId)).thenReturn(Optional.of(loan));
        when(memberRepository.findById(memberId)).thenReturn(Optional.of(member));
        when(membershipRepository.findFirstByMemberIdAndStatusOrderByEndDateDesc(memberId, "ACTIVE")).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.renewLoan(loanId, "renew"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Expired membership");
    }

    @Test
    void successfullyIssuesBookWhenAllChecksPass() {
        BookCopy copy = availableCopy();
        Member member = activeMember();
        BookEdition ed = new BookEdition();
        ed.setTitleId(titleId);
        BookTitle bt = new BookTitle();
        bt.setTitle("Clean Code");
        bt.setResourceType("BOOK");
        Institution inst = new Institution();
        inst.setTimezone("Asia/Kolkata");

        when(copyRepository.findByCodeForUpdate(instId, "ACC-001")).thenReturn(Optional.of(copy));
        when(memberRepository.findById(memberId)).thenReturn(Optional.of(member));
        when(membershipRepository.findFirstByMemberIdAndStatusOrderByEndDateDesc(memberId, "ACTIVE")).thenReturn(Optional.empty());
        when(editionRepository.findById(editionId)).thenReturn(Optional.of(ed));
        when(titleRepository.findById(titleId)).thenReturn(Optional.of(bt));
        when(policyRepository.findByInstitutionIdAndMemberTypeAndResourceType(instId, "STUDENT", "BOOK"))
                .thenReturn(Optional.of(new BorrowingPolicy()));
        when(loanRepository.countByMemberIdAndStatusIn(memberId, List.of("ACTIVE", "OVERDUE"))).thenReturn(0L);
        when(fineRepository.sumOutstandingByMember(memberId)).thenReturn(BigDecimal.ZERO);
        when(institutionRepository.findById(instId)).thenReturn(Optional.of(inst));
        when(holidayRepository.findApplicableHolidays(instId, branchId)).thenReturn(List.of());
        when(loanRepository.save(any())).thenAnswer(inv -> {
            Loan l = inv.getArgument(0);
            ReflectionTestUtils.setField(l, "id", UUID.randomUUID());
            return l;
        });
        when(userRepository.findById(any())).thenReturn(Optional.empty());

        var dto = service.issueBook("ACC-001", memberId, "issued");
        assertThat(dto.status()).isEqualTo("ACTIVE");
        assertThat(copy.getStatus()).isEqualTo("ISSUED");
        verify(copyRepository).save(copy);
    }

    @Test
    void returnBookQuarantinesDamagedCopyInsteadOfAllocatingQueue() {
        BookCopy copy = availableCopy();
        copy.setStatus("ISSUED");
        Member member = activeMember();
        Loan loan = new Loan();
        ReflectionTestUtils.setField(loan, "id", UUID.randomUUID());
        loan.setInstitutionId(instId);
        loan.setBranchId(branchId);
        loan.setCopyId(copyId);
        loan.setMemberId(memberId);
        loan.setStatus("ACTIVE");
        loan.setDueAt(Instant.now().plusSeconds(3600));

        BookEdition ed = new BookEdition();
        ed.setTitleId(titleId);
        BookTitle bt = new BookTitle();
        ReflectionTestUtils.setField(bt, "id", titleId);
        bt.setTitle("Clean Code");
        bt.setResourceType("BOOK");

        when(copyRepository.findByCodeForUpdate(instId, "ACC-001")).thenReturn(Optional.of(copy));
        when(loanRepository.findActiveByCopyIdForUpdate(copyId)).thenReturn(Optional.of(loan));
        when(memberRepository.findById(memberId)).thenReturn(Optional.of(member));
        when(editionRepository.findById(editionId)).thenReturn(Optional.of(ed));
        when(titleRepository.findById(titleId)).thenReturn(Optional.of(bt));
        when(policyRepository.findByInstitutionIdAndMemberTypeAndResourceType(instId, "STUDENT", "BOOK"))
                .thenReturn(Optional.of(new BorrowingPolicy()));
        when(holidayRepository.findApplicableHolidays(instId, branchId)).thenReturn(List.of());
        when(loanRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.findById(any())).thenReturn(Optional.empty());

        var dto = service.returnBook("ACC-001", "DAMAGED", "Water spill");
        assertThat(dto.status()).isEqualTo("RETURNED");
        assertThat(copy.getStatus()).isEqualTo("DAMAGED");
        verify(reservationService, never()).allocateNextInQueue(any(), any(), any());
    }

    @Test
    void returnBookAllocatesGoodCopyToWaitingReservation() {
        BookCopy copy = availableCopy();
        copy.setStatus("ISSUED");
        Member member = activeMember();
        Loan loan = new Loan();
        ReflectionTestUtils.setField(loan, "id", UUID.randomUUID());
        loan.setInstitutionId(instId);
        loan.setBranchId(branchId);
        loan.setCopyId(copyId);
        loan.setMemberId(memberId);
        loan.setStatus("ACTIVE");
        loan.setDueAt(Instant.now().plusSeconds(3600));

        BookEdition ed = new BookEdition();
        ed.setTitleId(titleId);
        BookTitle bt = new BookTitle();
        ReflectionTestUtils.setField(bt, "id", titleId);
        bt.setTitle("Clean Code");
        bt.setResourceType("BOOK");

        when(copyRepository.findByCodeForUpdate(instId, "ACC-001")).thenReturn(Optional.of(copy));
        when(loanRepository.findActiveByCopyIdForUpdate(copyId)).thenReturn(Optional.of(loan));
        when(memberRepository.findById(memberId)).thenReturn(Optional.of(member));
        when(editionRepository.findById(editionId)).thenReturn(Optional.of(ed));
        when(titleRepository.findById(titleId)).thenReturn(Optional.of(bt));
        when(policyRepository.findByInstitutionIdAndMemberTypeAndResourceType(instId, "STUDENT", "BOOK"))
                .thenReturn(Optional.of(new BorrowingPolicy()));
        when(holidayRepository.findApplicableHolidays(instId, branchId)).thenReturn(List.of());
        when(loanRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(reservationService.allocateNextInQueue(titleId, branchId, copy)).thenReturn(true);
        when(userRepository.findById(any())).thenReturn(Optional.empty());

        var dto = service.returnBook("ACC-001", "GOOD", null);
        assertThat(dto.status()).isEqualTo("RETURNED");
        verify(reservationService).allocateNextInQueue(titleId, branchId, copy);
    }
}
