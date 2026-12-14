package com.libraryos.finance.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.libraryos.circulation.service.DueDateCalculator;
import com.libraryos.finance.domain.*;
import com.libraryos.finance.repository.*;
import com.libraryos.iam.repository.InstitutionRepository;
import com.libraryos.iam.repository.UserRepository;
import com.libraryos.membership.domain.Member;
import com.libraryos.membership.repository.MemberRepository;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.config.LibraryOsProperties;
import com.libraryos.shared.exception.BusinessException;
import com.libraryos.shared.port.OutboxPort;
import com.libraryos.shared.security.UserPrincipal;
import com.libraryos.shared.util.HashUtils;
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
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FinanceServiceUnitTest {

    @Mock private FineRepository fineRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private PaymentAllocationRepository allocationRepository;
    @Mock private RefundRepository refundRepository;
    @Mock private PaymentWebhookEventRepository webhookEventRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private UserRepository userRepository;
    @Mock private InstitutionRepository institutionRepository;
    @Mock private OutboxPort outboxPort;
    @Mock private AuditService auditService;

    private FinanceService financeService;
    private UUID instId;
    private UUID branchId;
    private UUID memberId;

    @BeforeEach
    void setUp() {
        LibraryOsProperties props = new LibraryOsProperties(
                new LibraryOsProperties.Security("jwt-secret-long-enough-12345678901234", 15, 7, false, "Lax", 5, 15,
                        List.of(), "libraryos-mfa-32byte-aes-key-2026!", "sbx-secret-123"),
                null, null, null, null
        );
        financeService = new FinanceService(
                fineRepository, paymentRepository, allocationRepository, refundRepository,
                webhookEventRepository, new FineCalculationEngine(new DueDateCalculator()),
                new SandboxPaymentGatewayProvider(props), memberRepository, userRepository,
                institutionRepository, outboxPort, auditService, new ObjectMapper(), props
        );
        instId = UUID.randomUUID();
        branchId = UUID.randomUUID();
        memberId = UUID.randomUUID();

        UserPrincipal admin = new UserPrincipal(UUID.randomUUID(), instId, branchId, "admin@libraryos.local",
                "Admin", "hash", true, 0, Set.of("LIBRARY_ADMIN"), Set.of("FINE_COLLECT", "FINE_WAIVE"));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(admin, null, admin.getAuthorities()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void partialPaymentFollowedByFullPaymentSettlesFine() {
        Member member = new Member();
        ReflectionTestUtils.setField(member, "id", memberId);
        member.setInstitutionId(instId);
        member.setUserId(UUID.randomUUID());

        Fine fine = new Fine();
        ReflectionTestUtils.setField(fine, "id", UUID.randomUUID());
        fine.setInstitutionId(instId);
        fine.setMemberId(memberId);
        fine.setAmount(new BigDecimal("100.00"));
        fine.setPaidAmount(BigDecimal.ZERO);
        fine.setWaivedAmount(BigDecimal.ZERO);
        fine.setStatus("UNPAID");

        when(memberRepository.findById(memberId)).thenReturn(Optional.of(member));
        when(fineRepository.sumOutstandingByMember(memberId)).thenReturn(new BigDecimal("100.00"), new BigDecimal("60.00"));
        when(fineRepository.findByMemberIdAndStatusInOrderByCreatedAtAsc(memberId, List.of("UNPAID", "PARTIALLY_PAID")))
                .thenReturn(List.of(fine));
        when(paymentRepository.save(any())).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            ReflectionTestUtils.setField(p, "id", UUID.randomUUID());
            return p;
        });
        when(userRepository.findById(any())).thenReturn(Optional.empty());

        financeService.recordPayment(memberId, new BigDecimal("40.00"), "CASH", "idemp-1", null);
        assertThat(fine.getStatus()).isEqualTo("PARTIALLY_PAID");
        assertThat(fine.getPaidAmount()).isEqualByComparingTo("40.00");

        financeService.recordPayment(memberId, new BigDecimal("60.00"), "UPI", "idemp-2", null);
        assertThat(fine.getStatus()).isEqualTo("PAID");
        assertThat(fine.getRemainingBalance()).isEqualByComparingTo("0.00");
    }

    @Test
    void refundExceedingOriginalPaymentIsRejected() {
        UUID paymentId = UUID.randomUUID();
        Payment p = new Payment();
        p.setInstitutionId(instId);
        p.setAmount(new BigDecimal("50.00"));
        p.setStatus("SUCCEEDED");

        when(paymentRepository.findById(paymentId)).thenReturn(Optional.of(p));
        when(refundRepository.sumRefundedForPayment(paymentId)).thenReturn(new BigDecimal("20.00"));

        assertThatThrownBy(() -> financeService.refundPayment(paymentId, new BigDecimal("35.00"), "Over-refund"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("exceeds refundable balance");
    }

    @Test
    void duplicateWebhookEventIsIdempotentlyIgnored() {
        String payload = "{\"eventId\":\"evt_dup_1\",\"orderId\":\"order_sbx_1\",\"status\":\"SUCCEEDED\"}";
        String sig = HashUtils.hmacSha256Hex("sbx-secret-123", payload);

        when(webhookEventRepository.existsByEventId("evt_dup_1")).thenReturn(true);

        var res = financeService.processWebhook(payload, sig);
        assertThat(res).containsEntry("status", "DUPLICATE_IGNORED");
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void waivesFineAndUpdatesStatusToWaived() {
        UUID fineId = UUID.randomUUID();
        Fine fine = new Fine();
        ReflectionTestUtils.setField(fine, "id", fineId);
        fine.setInstitutionId(instId);
        fine.setAmount(new BigDecimal("40.00"));
        fine.setPaidAmount(BigDecimal.ZERO);
        fine.setWaivedAmount(BigDecimal.ZERO);
        fine.setStatus("UNPAID");

        when(fineRepository.findById(fineId)).thenReturn(Optional.of(fine));
        when(fineRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Fine waived = financeService.waiveFine(fineId, null, "First-time student waiver");
        assertThat(waived.getStatus()).isEqualTo("WAIVED");
        assertThat(waived.getWaivedAmount()).isEqualByComparingTo("40.00");
        assertThat(waived.getRemainingBalance()).isEqualByComparingTo("0.00");
    }
}
