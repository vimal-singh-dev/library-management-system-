package com.libraryos.finance.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.libraryos.circulation.domain.BorrowingPolicy;
import com.libraryos.circulation.domain.Holiday;
import com.libraryos.circulation.domain.Loan;
import com.libraryos.finance.domain.*;
import com.libraryos.finance.repository.*;
import com.libraryos.iam.domain.Institution;
import com.libraryos.iam.domain.User;
import com.libraryos.iam.repository.InstitutionRepository;
import com.libraryos.iam.repository.UserRepository;
import com.libraryos.membership.domain.Member;
import com.libraryos.membership.repository.MemberRepository;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.exception.BusinessException;
import com.libraryos.shared.exception.ConflictException;
import com.libraryos.shared.exception.ForbiddenOperationException;
import com.libraryos.shared.exception.ResourceNotFoundException;
import com.libraryos.shared.port.OutboxPort;
import com.libraryos.shared.security.SecurityUtils;
import com.libraryos.shared.security.UserPrincipal;
import com.libraryos.shared.util.HashUtils;
import com.libraryos.shared.util.MoneyUtils;
import com.libraryos.shared.config.LibraryOsProperties;
import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service
public class FinanceService {

    private final FineRepository fineRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentAllocationRepository allocationRepository;
    private final RefundRepository refundRepository;
    private final PaymentWebhookEventRepository webhookEventRepository;
    private final FineCalculationEngine fineCalculationEngine;
    private final PaymentGatewayProvider paymentGatewayProvider;
    private final MemberRepository memberRepository;
    private final UserRepository userRepository;
    private final InstitutionRepository institutionRepository;
    private final OutboxPort outboxPort;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final LibraryOsProperties properties;

    public FinanceService(
            FineRepository fineRepository,
            PaymentRepository paymentRepository,
            PaymentAllocationRepository allocationRepository,
            RefundRepository refundRepository,
            PaymentWebhookEventRepository webhookEventRepository,
            FineCalculationEngine fineCalculationEngine,
            PaymentGatewayProvider paymentGatewayProvider,
            MemberRepository memberRepository,
            UserRepository userRepository,
            InstitutionRepository institutionRepository,
            OutboxPort outboxPort,
            AuditService auditService,
            ObjectMapper objectMapper,
            LibraryOsProperties properties
    ) {
        this.fineRepository = fineRepository;
        this.paymentRepository = paymentRepository;
        this.allocationRepository = allocationRepository;
        this.refundRepository = refundRepository;
        this.webhookEventRepository = webhookEventRepository;
        this.fineCalculationEngine = fineCalculationEngine;
        this.paymentGatewayProvider = paymentGatewayProvider;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.institutionRepository = institutionRepository;
        this.outboxPort = outboxPort;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    public record SandboxCheckoutResponse(Payment payment, String providerOrderId, String checkoutHint, String sampleWebhookSignature) {}

    @Transactional
    public Fine assessOverdueFineIfApplicable(Loan loan, Instant returnedAt, BorrowingPolicy policy, List<Holiday> holidays) {
        Institution inst = institutionRepository.findById(loan.getInstitutionId()).orElseThrow();
        var assessment = fineCalculationEngine.calculateOverdueFine(
                loan.getDueAt(), returnedAt, inst.getTimezone(), policy, holidays);
        if (assessment.amount().compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return createFine(loan.getInstitutionId(), loan.getBranchId(), loan.getMemberId(), loan.getId(),
                "OVERDUE", assessment.amount(),
                "Overdue return (" + assessment.billableDays() + " billable days)");
    }

    @Transactional
    public Fine createFine(UUID institutionId, UUID branchId, UUID memberId, UUID loanId,
                           String fineType, BigDecimal amount, String description) {
        BigDecimal scaled = MoneyUtils.scale(amount);
        if (scaled.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_FINE_AMOUNT", "Fine amount must be positive.");
        }
        Institution inst = institutionRepository.findById(institutionId).orElseThrow();
        Fine fine = new Fine();
        fine.setInstitutionId(institutionId);
        fine.setBranchId(branchId);
        fine.setMemberId(memberId);
        fine.setLoanId(loanId);
        fine.setFineType(fineType.toUpperCase());
        fine.setCurrency(inst.getCurrency());
        fine.setAmount(scaled);
        fine.setStatus("UNPAID");
        fine.setDescription(description);
        Fine saved = fineRepository.save(fine);

        Member m = memberRepository.findById(memberId).orElse(null);
        if (m != null) {
            User u = userRepository.findById(m.getUserId()).orElse(null);
            if (u != null) {
                outboxPort.publish(institutionId, "FINE", saved.getId().toString(), "FINE_GENERATED",
                        "fine-" + saved.getId(),
                        Map.of("userId", u.getId().toString(), "email", u.getEmail(),
                                "amount", scaled.toPlainString(), "reason", Objects.toString(description, fineType)));
            }
        }
        auditService.log("FINE_CREATED", "FINE", saved.getId().toString(),
                Map.of("memberId", memberId.toString(), "amount", scaled.toPlainString(), "type", fineType));
        return saved;
    }

    @Transactional
    public Payment recordPayment(UUID memberId, BigDecimal amount, String method, String idempotencyKey, UUID specificFineId) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        Member member = memberRepository.findById(memberId).orElseThrow(() -> new ResourceNotFoundException("Member not found"));
        SecurityUtils.assertInstitutionAccess(member.getInstitutionId());
        if (!actor.hasPermission("FINE_COLLECT") && !member.getUserId().equals(actor.getUserId())) {
            throw new ForbiddenOperationException("Not authorized to record payment for another member.");
        }

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var existing = paymentRepository.findByIdempotencyKey(idempotencyKey.trim());
            if (existing.isPresent()) {
                return existing.get();
            }
        }

        BigDecimal payAmount = MoneyUtils.scale(amount);
        if (payAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_PAYMENT_AMOUNT", "Payment amount must be greater than zero.");
        }

        BigDecimal totalOutstanding = fineRepository.sumOutstandingByMember(memberId);
        if (payAmount.compareTo(totalOutstanding) > 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "PAYMENT_EXCEEDS_OUTSTANDING",
                    "Payment amount (" + payAmount + ") exceeds outstanding fines (" + totalOutstanding + ").");
        }

        String normalizedMethod = method != null ? method.trim().toUpperCase() : "CASH";
        if ("SANDBOX_GATEWAY".equals(normalizedMethod) && !actor.hasPermission("FINE_COLLECT")) {
            // Members initiating online payment should use initiateSandboxCheckout; direct CASH/CARD/UPI is staff-only
        }
        if (("CASH".equals(normalizedMethod) || "CARD".equals(normalizedMethod) || "UPI".equals(normalizedMethod))
                && !actor.hasPermission("FINE_COLLECT")) {
            throw new ForbiddenOperationException("Only library staff can record offline cash/card/UPI collections.");
        }

        String key = (idempotencyKey != null && !idempotencyKey.isBlank()) ? idempotencyKey.trim() : UUID.randomUUID().toString();
        Payment payment = new Payment();
        payment.setInstitutionId(member.getInstitutionId());
        payment.setMemberId(memberId);
        payment.setAmount(payAmount);
        payment.setMethod(normalizedMethod);
        payment.setProvider("SANDBOX");
        payment.setIdempotencyKey(key);
        payment.setStatus("SUCCEEDED");
        payment.setReceiptNumber("RCP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        payment.setRecordedBy(actor.getUserId());
        payment.setPaidAt(Instant.now());
        Payment savedPayment = paymentRepository.save(payment);

        allocatePaymentToFines(savedPayment, specificFineId);
        notifyPaymentCompleted(member, savedPayment);
        auditService.log("PAYMENT_RECORDED", "PAYMENT", savedPayment.getId().toString(),
                Map.of("amount", payAmount.toPlainString(), "method", normalizedMethod, "receipt", savedPayment.getReceiptNumber()));
        return savedPayment;
    }

    @Transactional
    public SandboxCheckoutResponse initiateSandboxCheckout(UUID memberId, BigDecimal amount, String idempotencyKey) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        Member member = memberRepository.findById(memberId).orElseThrow(() -> new ResourceNotFoundException("Member not found"));
        SecurityUtils.assertInstitutionAccess(member.getInstitutionId());
        if (!actor.hasPermission("FINE_COLLECT") && !member.getUserId().equals(actor.getUserId())) {
            throw new ForbiddenOperationException("Cannot initiate payment for another member.");
        }

        String key = (idempotencyKey != null && !idempotencyKey.isBlank()) ? idempotencyKey.trim() : UUID.randomUUID().toString();
        var existing = paymentRepository.findByIdempotencyKey(key);
        if (existing.isPresent()) {
            Payment p = existing.get();
            return new SandboxCheckoutResponse(p, p.getProviderOrderId(), "SANDBOX_MODE_READY", null);
        }

        BigDecimal payAmount = MoneyUtils.scale(amount);
        BigDecimal totalOutstanding = fineRepository.sumOutstandingByMember(memberId);
        if (payAmount.compareTo(BigDecimal.ZERO) <= 0 || payAmount.compareTo(totalOutstanding) > 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_PAYMENT_AMOUNT",
                    "Amount must be positive and not exceed outstanding fines (" + totalOutstanding + ").");
        }

        Payment payment = new Payment();
        payment.setInstitutionId(member.getInstitutionId());
        payment.setMemberId(memberId);
        payment.setAmount(payAmount);
        payment.setMethod("SANDBOX_GATEWAY");
        payment.setProvider(paymentGatewayProvider.getProviderName());
        payment.setIdempotencyKey(key);
        payment.setStatus("PENDING");
        payment.setReceiptNumber("RCP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        payment.setRecordedBy(actor.getUserId());
        Payment saved = paymentRepository.save(payment);

        var order = paymentGatewayProvider.createOrder(saved.getId(), payAmount, saved.getCurrency(), saved.getReceiptNumber());
        saved.setProviderOrderId(order.providerOrderId());
        paymentRepository.save(saved);

        String samplePayload = "{\"eventId\":\"evt_" + saved.getId().toString().substring(0, 8) + "\",\"orderId\":\"" + order.providerOrderId() + "\",\"status\":\"SUCCEEDED\",\"providerPaymentId\":\"pay_sbx_" + saved.getId().toString().substring(0, 8) + "\"}";
        String sampleSig = HashUtils.hmacSha256Hex(properties.security().webhookSecret(), samplePayload);
        return new SandboxCheckoutResponse(saved, order.providerOrderId(), order.checkoutHint(), sampleSig);
    }

    @Transactional
    public Map<String, Object> processWebhook(String rawPayload, String signatureHeader) {
        boolean sigValid = paymentGatewayProvider.verifyWebhookSignature(rawPayload, signatureHeader);
        Map<String, Object> body;
        try {
            body = objectMapper.readValue(rawPayload, new TypeReference<>() {});
        } catch (Exception e) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_WEBHOOK_JSON", "Malformed webhook payload.");
        }

        String eventId = String.valueOf(body.getOrDefault("eventId", ""));
        if (eventId.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "MISSING_EVENT_ID", "Webhook eventId is required.");
        }

        if (!sigValid) {
            PaymentWebhookEvent rejected = new PaymentWebhookEvent();
            rejected.setProvider(paymentGatewayProvider.getProviderName());
            rejected.setEventId(eventId + "_invalid_" + System.currentTimeMillis());
            rejected.setSignatureValid(false);
            rejected.setPayload(body);
            webhookEventRepository.save(rejected);
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_WEBHOOK_SIGNATURE", "Webhook signature verification failed.");
        }

        if (webhookEventRepository.existsByEventId(eventId)) {
            return Map.of("status", "DUPLICATE_IGNORED", "eventId", eventId);
        }

        PaymentWebhookEvent evt = new PaymentWebhookEvent();
        evt.setProvider(paymentGatewayProvider.getProviderName());
        evt.setEventId(eventId);
        evt.setSignatureValid(true);
        evt.setPayload(body);
        webhookEventRepository.save(evt);

        String orderId = String.valueOf(body.get("orderId"));
        String status = String.valueOf(body.getOrDefault("status", "SUCCEEDED"));
        Payment payment = paymentRepository.findByProviderOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found for orderId: " + orderId));

        if ("PENDING".equals(payment.getStatus())) {
            if ("SUCCEEDED".equalsIgnoreCase(status)) {
                payment.setStatus("SUCCEEDED");
                payment.setProviderPaymentId(String.valueOf(body.getOrDefault("providerPaymentId", "pay_sbx_" + UUID.randomUUID().toString().substring(0, 8))));
                payment.setPaidAt(Instant.now());
                paymentRepository.save(payment);
                allocatePaymentToFines(payment, null);
                memberRepository.findById(payment.getMemberId()).ifPresent(m -> notifyPaymentCompleted(m, payment));
            } else {
                payment.setStatus("FAILED");
                payment.setFailureReason(String.valueOf(body.getOrDefault("reason", "Gateway payment failed")));
                paymentRepository.save(payment);
            }
        }
        return Map.of("status", "PROCESSED", "paymentStatus", payment.getStatus(), "receiptNumber", payment.getReceiptNumber());
    }

    @Transactional
    public Fine waiveFine(UUID fineId, BigDecimal waiveAmount, String reason) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        Fine fine = fineRepository.findById(fineId).orElseThrow(() -> new ResourceNotFoundException("Fine not found"));
        SecurityUtils.assertInstitutionAccess(fine.getInstitutionId());

        BigDecimal remaining = fine.getRemainingBalance();
        BigDecimal toWaive = (waiveAmount == null) ? remaining : MoneyUtils.scale(waiveAmount);
        if (toWaive.compareTo(BigDecimal.ZERO) <= 0 || toWaive.compareTo(remaining) > 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_WAIVE_AMOUNT",
                    "Waive amount must be positive and <= remaining fine balance (" + remaining + ").");
        }
        fine.setWaivedAmount(fine.getWaivedAmount().add(toWaive));
        fine.setWaivedBy(actor.getUserId());
        fine.setWaiveReason(reason);
        fine.setStatus(fine.getRemainingBalance().compareTo(BigDecimal.ZERO) == 0 ? "WAIVED" : "PARTIALLY_PAID");
        fine.setUpdatedAt(Instant.now());
        Fine saved = fineRepository.save(fine);
        auditService.log("FINE_WAIVED", "FINE", fineId.toString(),
                Map.of("waivedAmount", toWaive.toPlainString(), "reason", reason));
        return saved;
    }

    @Transactional
    public Refund refundPayment(UUID paymentId, BigDecimal refundAmount, String reason) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        Payment payment = paymentRepository.findById(paymentId).orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        SecurityUtils.assertInstitutionAccess(payment.getInstitutionId());
        if (!"SUCCEEDED".equals(payment.getStatus()) && !"PARTIALLY_REFUNDED".equals(payment.getStatus())) {
            throw new ConflictException("PAYMENT_NOT_REFUNDABLE", "Only succeeded payments can be refunded.");
        }

        BigDecimal alreadyRefunded = refundRepository.sumRefundedForPayment(paymentId);
        BigDecimal maxRefundable = payment.getAmount().subtract(alreadyRefunded);
        BigDecimal requested = MoneyUtils.scale(refundAmount);
        if (requested.compareTo(BigDecimal.ZERO) <= 0 || requested.compareTo(maxRefundable) > 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "REFUND_EXCEEDS_PAYMENT",
                    "Refund amount (" + requested + ") exceeds refundable balance (" + maxRefundable + ").");
        }

        Refund refund = new Refund();
        refund.setPaymentId(paymentId);
        refund.setAmount(requested);
        refund.setReason(reason);
        refund.setProcessedBy(actor.getUserId());
        Refund saved = refundRepository.save(refund);

        payment.setStatus(requested.compareTo(maxRefundable) == 0 ? "REFUNDED" : "PARTIALLY_REFUNDED");
        paymentRepository.save(payment);
        auditService.log("PAYMENT_REFUNDED", "PAYMENT", paymentId.toString(),
                Map.of("refundAmount", requested.toPlainString(), "reason", reason));
        return saved;
    }

    public byte[] generateReceiptPdf(UUID paymentId) {
        Payment p = paymentRepository.findById(paymentId).orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        SecurityUtils.assertInstitutionAccess(p.getInstitutionId());
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document();
            PdfWriter.getInstance(doc, out);
            doc.open();
            Font h1 = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
            Font body = FontFactory.getFont(FontFactory.HELVETICA, 11);
            doc.add(new Paragraph("LibraryOS — Payment Receipt", h1));
            doc.add(new Paragraph("Receipt Number: " + p.getReceiptNumber(), body));
            doc.add(new Paragraph("Amount: " + p.getCurrency() + " " + p.getAmount(), body));
            doc.add(new Paragraph("Method: " + p.getMethod() + " (" + p.getProvider() + ")", body));
            doc.add(new Paragraph("Status: " + p.getStatus(), body));
            doc.add(new Paragraph("Date (UTC): " + Objects.toString(p.getPaidAt(), p.getCreatedAt().toString()), body));
            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to render receipt PDF", e);
        }
    }

    @Transactional(readOnly = true)
    public Page<Fine> listMemberFines(UUID memberId, Pageable pageable) {
        return fineRepository.findByMemberIdOrderByCreatedAtDesc(memberId, pageable);
    }

    private void allocatePaymentToFines(Payment payment, UUID specificFineId) {
        BigDecimal remainingToAllocate = payment.getAmount();
        List<Fine> targets = specificFineId != null
                ? List.of(fineRepository.findById(specificFineId).orElseThrow(() -> new ResourceNotFoundException("Fine not found")))
                : fineRepository.findByMemberIdAndStatusInOrderByCreatedAtAsc(payment.getMemberId(), List.of("UNPAID", "PARTIALLY_PAID"));

        for (Fine fine : targets) {
            if (remainingToAllocate.compareTo(BigDecimal.ZERO) <= 0) break;
            BigDecimal balance = fine.getRemainingBalance();
            if (balance.compareTo(BigDecimal.ZERO) <= 0) continue;

            BigDecimal allocAmt = MoneyUtils.min(remainingToAllocate, balance);
            fine.setPaidAmount(fine.getPaidAmount().add(allocAmt));
            fine.setStatus(fine.getRemainingBalance().compareTo(BigDecimal.ZERO) == 0 ? "PAID" : "PARTIALLY_PAID");
            fine.setUpdatedAt(Instant.now());
            fineRepository.save(fine);

            PaymentAllocation alloc = new PaymentAllocation();
            alloc.setPaymentId(payment.getId());
            alloc.setFineId(fine.getId());
            alloc.setAllocatedAmount(allocAmt);
            allocationRepository.save(alloc);

            remainingToAllocate = remainingToAllocate.subtract(allocAmt);
        }
    }

    private void notifyPaymentCompleted(Member member, Payment payment) {
        User u = userRepository.findById(member.getUserId()).orElse(null);
        if (u != null) {
            outboxPort.publish(member.getInstitutionId(), "PAYMENT", payment.getId().toString(), "PAYMENT_COMPLETED",
                    "pay-" + payment.getId(),
                    Map.of("userId", u.getId().toString(), "email", u.getEmail(),
                            "amount", payment.getAmount().toPlainString(),
                            "method", payment.getMethod(),
                            "receipt", payment.getReceiptNumber()));
        }
    }
}
