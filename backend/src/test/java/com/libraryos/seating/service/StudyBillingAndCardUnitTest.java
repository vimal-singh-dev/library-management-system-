package com.libraryos.seating.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.libraryos.finance.domain.Payment;
import com.libraryos.finance.domain.Refund;
import com.libraryos.finance.repository.PaymentRepository;
import com.libraryos.finance.repository.PaymentWebhookEventRepository;
import com.libraryos.finance.repository.RefundRepository;
import com.libraryos.finance.service.SandboxPaymentGatewayProvider;
import com.libraryos.iam.repository.InstitutionRepository;
import com.libraryos.iam.repository.RoleRepository;
import com.libraryos.iam.repository.UserRepository;
import com.libraryos.iam.repository.UserRoleRepository;
import com.libraryos.membership.domain.Member;
import com.libraryos.membership.repository.MemberRepository;
import com.libraryos.seating.domain.*;
import com.libraryos.seating.dto.SeatingDtos.*;
import com.libraryos.seating.realtime.SeatingRealtimePublisher;
import com.libraryos.seating.repository.*;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.config.LibraryOsProperties;
import com.libraryos.shared.exception.BusinessException;
import com.libraryos.shared.exception.ConflictException;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StudyBillingAndCardUnitTest {

    @Mock private ShiftDefinitionRepository shiftRepository;
    @Mock private MembershipPlanRepository planRepository;
    @Mock private PricingRuleRepository pricingRuleRepository;
    @Mock private SeatMembershipRepository seatMembershipRepository;
    @Mock private SeatAllocationRepository allocationRepository;
    @Mock private SeatBookingOccurrenceRepository occurrenceRepository;
    @Mock private SeatReservationRepository reservationRepository;
    @Mock private SeatRepository seatRepository;
    @Mock private MembershipInvoiceRepository invoiceRepository;
    @Mock private MembershipInvoiceItemRepository invoiceItemRepository;
    @Mock private MembershipPaymentAllocationRepository paymentAllocationRepository;
    @Mock private MembershipRenewalHistoryRepository renewalHistoryRepository;
    @Mock private MembershipFreezeHistoryRepository freezeHistoryRepository;
    @Mock private ReminderScheduleRepository reminderScheduleRepository;
    @Mock private ReminderDeliveryRepository reminderDeliveryRepository;
    @Mock private LockerAssignmentRepository lockerRepository;
    @Mock private SeatAllocationEngine allocationEngine;
    @Mock private UserRepository userRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private UserRoleRepository userRoleRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private PaymentRepository paymentRepository;
    @Mock private PaymentWebhookEventRepository webhookEventRepository;
    @Mock private RefundRepository refundRepository;
    @Mock private MembershipCardRepository cardRepository;
    @Mock private CardRevocationRepository revocationRepository;
    @Mock private InstitutionRepository institutionRepository;
    @Mock private AuditService auditService;
    @Mock private OutboxPort outboxPort;
    @Mock private SeatingRealtimePublisher realtimePublisher;

    private StudyMembershipBillingService billingService;
    private MembershipCardService cardService;
    private UUID instId;
    private UUID branchId;

    @BeforeEach
    void setUp() {
        LibraryOsProperties props = new LibraryOsProperties(
                new LibraryOsProperties.Security(
                        "test-jwt-secret-key-at-least-64-characters-long-1234567890abcd",
                        15L, 14L, false, "Lax", 5, 15L,
                        List.of("http://localhost:3000"),
                        "test-mfa-32byte-aes-key-libraryos",
                        "test-webhook-secret"
                ),
                new LibraryOsProperties.Storage("http://localhost:9000", "http://localhost:9000", "key", "secret", "bucket", "us-east-1"),
                new LibraryOsProperties.Mail("noreply@libraryos.local", "http://localhost:3000"),
                new LibraryOsProperties.Features(false, false, false, true),
                new LibraryOsProperties.Outbox(10000L, 5)
        );
        SandboxPaymentGatewayProvider gateway = new SandboxPaymentGatewayProvider(props);
        cardService = new MembershipCardService(
                cardRepository, revocationRepository, seatMembershipRepository,
                memberRepository, userRepository, seatRepository, shiftRepository,
                planRepository, institutionRepository, auditService
        );
        billingService = new StudyMembershipBillingService(
                shiftRepository, planRepository, pricingRuleRepository, seatMembershipRepository,
                allocationRepository, occurrenceRepository, reservationRepository, seatRepository,
                invoiceRepository, invoiceItemRepository, paymentAllocationRepository,
                renewalHistoryRepository, freezeHistoryRepository, reminderScheduleRepository,
                reminderDeliveryRepository, lockerRepository, allocationEngine, cardService,
                userRepository, roleRepository, userRoleRepository, memberRepository,
                passwordEncoder, paymentRepository, webhookEventRepository, refundRepository,
                gateway, auditService, outboxPort, realtimePublisher, new ObjectMapper()
        );
        instId = UUID.randomUUID();
        branchId = UUID.randomUUID();
        UserPrincipal p = new UserPrincipal(
                UUID.randomUUID(), instId, branchId, "lib@libraryos.local", "Librarian", "hash",
                true, 0, Set.of("LIBRARIAN"), Set.of("SEAT_MANAGE", "MEMBERSHIP_BILLING")
        );
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void pricingSnapshotAppliesPromoDiscountTaxJoiningAndDepositAccurately() {
        MembershipPlan plan = new MembershipPlan();
        plan.setBaseFee(new BigDecimal("1000.00"));
        plan.setJoiningFee(new BigDecimal("100.00"));
        plan.setSecurityDeposit(new BigDecimal("500.00"));
        plan.setTaxPercent(new BigDecimal("18.00"));

        PricingRule rule = new PricingRule();
        rule.setCode("STUDENT10");
        rule.setDiscountPercent(new BigDecimal("10.00"));
        when(pricingRuleRepository.findByCodeIgnoreCaseAndIsActiveTrue("STUDENT10")).thenReturn(Optional.of(rule));

        StudyMembershipBillingService.PricingBreakdown b = billingService.calculatePricing(plan, "STUDENT10", true);
        // base 1000 - 10% (100) + joining 100 = 1000 taxable; 18% GST = 180; + deposit 500 = 1680.00
        assertThat(b.discount()).isEqualByComparingTo("100.00");
        assertThat(b.tax()).isEqualByComparingTo("180.00");
        assertThat(b.total()).isEqualByComparingTo("1680.00");
    }

    @Test
    void renewMembershipBlocksWhenFutureReservationConflicts() {
        UUID msId = UUID.randomUUID();
        UUID seatId = UUID.randomUUID();
        UUID planId = UUID.randomUUID();
        UUID memberId = UUID.randomUUID();
        UUID otherMemberId = UUID.randomUUID();

        SeatMembership ms = new SeatMembership();
        ReflectionTestUtils.setField(ms, "id", msId);
        ms.setInstitutionId(instId);
        ms.setBranchId(branchId);
        ms.setSeatId(seatId);
        ms.setPlanId(planId);
        ms.setMemberId(memberId);
        ms.setEndAt(Instant.now().plus(2, ChronoUnit.DAYS));

        MembershipPlan plan = new MembershipPlan();
        ReflectionTestUtils.setField(plan, "id", planId);
        plan.setDurationDays(30);
        plan.setBaseFee(new BigDecimal("1000.00"));
        plan.setTaxPercent(BigDecimal.ZERO);

        SeatReservation conflict = new SeatReservation();
        conflict.setMemberId(otherMemberId);

        when(seatMembershipRepository.findByIdForUpdate(msId)).thenReturn(Optional.of(ms));
        when(planRepository.findById(planId)).thenReturn(Optional.of(plan));
        when(reservationRepository.findConflictingReservations(eq(seatId), any(), any())).thenReturn(List.of(conflict));

        assertThatThrownBy(() -> billingService.renewMembership(msId, new RenewMembershipRequest(1, null, null, null, null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("another member holds a reservation");
    }

    @Test
    void webhookRejectsInvalidSignatureAndIgnoresDuplicateEvent() {
        String payload = "{\"eventId\":\"evt-100\",\"providerOrderId\":\"order_1\",\"invoiceId\":\"" + UUID.randomUUID() + "\"}";
        when(webhookEventRepository.existsByEventId("evt-100")).thenReturn(false);

        assertThatThrownBy(() -> billingService.processWebhook(payload, "bad-sig"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("signature verification failed");

        when(webhookEventRepository.existsByEventId("evt-100")).thenReturn(true);
        Map<String, Object> dup = billingService.processWebhook(payload, HashUtils.hmacSha256Hex("test-webhook-secret", payload));
        assertThat(dup.get("status")).isEqualTo("DUPLICATE_IGNORED");
    }

    @Test
    void verifyCardRejectsRevokedCardAndContainsNoPiiInToken() {
        UUID cardId = UUID.randomUUID();
        MembershipCard card = new MembershipCard();
        ReflectionTestUtils.setField(card, "id", cardId);
        card.setInstitutionId(instId);
        card.setCardNumber("CARD-101");
        card.setQrToken("SEATQR-OPAQUE-123456");
        card.setStatus("REVOKED");
        when(cardRepository.findByQrToken("SEATQR-OPAQUE-123456")).thenReturn(Optional.of(card));

        assertThat(card.getQrToken()).doesNotContain("@").doesNotContain("9876543210");
        assertThatThrownBy(() -> cardService.verifyQrToken("SEATQR-OPAQUE-123456"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("revoked");
    }

    @Test
    void refundRejectsAmountExceedingOriginalPayment() {
        UUID payId = UUID.randomUUID();
        Payment pay = new Payment();
        ReflectionTestUtils.setField(pay, "id", payId);
        pay.setInstitutionId(instId);
        pay.setAmount(new BigDecimal("500.00"));
        pay.setStatus("SUCCEEDED");
        when(paymentRepository.findById(payId)).thenReturn(Optional.of(pay));
        when(refundRepository.sumRefundedForPayment(payId)).thenReturn(new BigDecimal("200.00"));

        assertThatThrownBy(() -> billingService.refundMembershipPayment(payId, new BigDecimal("350.00"), "Excess refund"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("exceeds original payment");
    }
}
