package com.libraryos.finance.controller;

import com.libraryos.finance.domain.*;
import com.libraryos.finance.repository.FineRepository;
import com.libraryos.finance.repository.PaymentRepository;
import com.libraryos.finance.repository.RefundRepository;
import com.libraryos.finance.service.FinanceService;
import com.libraryos.finance.service.FinanceService.SandboxCheckoutResponse;
import com.libraryos.membership.domain.Member;
import com.libraryos.membership.repository.MemberRepository;
import com.libraryos.shared.exception.ForbiddenOperationException;
import com.libraryos.shared.exception.ResourceNotFoundException;
import com.libraryos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class FinanceController {

    private final FinanceService financeService;
    private final FineRepository fineRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final MemberRepository memberRepository;

    public FinanceController(
            FinanceService financeService,
            FineRepository fineRepository,
            PaymentRepository paymentRepository,
            RefundRepository refundRepository,
            MemberRepository memberRepository
    ) {
        this.financeService = financeService;
        this.fineRepository = fineRepository;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.memberRepository = memberRepository;
    }

    public record CreateFineRequest(@NotNull UUID memberId, UUID branchId, UUID loanId, @NotBlank String fineType, @NotNull BigDecimal amount, String description) {}
    public record RecordPaymentRequest(@NotNull UUID memberId, @NotNull BigDecimal amount, @NotBlank String method, UUID fineId) {}
    public record SandboxCheckoutRequest(UUID memberId, @NotNull BigDecimal amount) {}
    public record WaiveFineRequest(BigDecimal waiveAmount, @NotBlank String reason) {}
    public record RefundRequest(@NotNull BigDecimal amount, @NotBlank String reason) {}

    @GetMapping("/fines")
    @PreAuthorize("hasAuthority('FINE_READ')")
    public Page<Fine> listFines(
            @RequestParam(required = false) UUID memberId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        var actor = SecurityUtils.requirePrincipal();
        if (actor.hasPermission("FINE_COLLECT") || actor.hasPermission("FINE_WAIVE")) {
            if (memberId != null) {
                return fineRepository.findByMemberIdOrderByCreatedAtDesc(memberId, PageRequest.of(page, Math.min(size, 100)));
            }
            return fineRepository.findByInstitutionIdOrderByCreatedAtDesc(actor.getInstitutionId(), PageRequest.of(page, Math.min(size, 100)));
        }
        Member myMember = memberRepository.findByUserId(actor.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Member profile not found"));
        if (memberId != null && !memberId.equals(myMember.getId())) {
            throw new ForbiddenOperationException("Cannot view another member's fines.");
        }
        return fineRepository.findByMemberIdOrderByCreatedAtDesc(myMember.getId(), PageRequest.of(page, Math.min(size, 100)));
    }

    @PostMapping("/fines")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('FINE_COLLECT')")
    public Fine createManualFine(@Valid @RequestBody CreateFineRequest req) {
        var actor = SecurityUtils.requirePrincipal();
        return financeService.createFine(actor.getInstitutionId(),
                req.branchId() != null ? req.branchId() : actor.getBranchId(),
                req.memberId(), req.loanId(), req.fineType(), req.amount(), req.description());
    }

    @PostMapping("/fines/{fineId}/waive")
    @PreAuthorize("hasAuthority('FINE_WAIVE')")
    public Fine waiveFine(@PathVariable UUID fineId, @Valid @RequestBody WaiveFineRequest req) {
        return financeService.waiveFine(fineId, req.waiveAmount(), req.reason());
    }

    @GetMapping("/payments")
    @PreAuthorize("hasAuthority('FINE_READ')")
    public Page<Payment> listPayments(
            @RequestParam(required = false) UUID memberId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        var actor = SecurityUtils.requirePrincipal();
        if (actor.hasPermission("FINE_COLLECT") || actor.hasPermission("FINE_WAIVE")) {
            return memberId != null
                    ? paymentRepository.findByMemberIdOrderByCreatedAtDesc(memberId, PageRequest.of(page, Math.min(size, 100)))
                    : paymentRepository.findByInstitutionIdOrderByCreatedAtDesc(actor.getInstitutionId(), PageRequest.of(page, Math.min(size, 100)));
        }
        Member myMember = memberRepository.findByUserId(actor.getUserId()).orElseThrow();
        return paymentRepository.findByMemberIdOrderByCreatedAtDesc(myMember.getId(), PageRequest.of(page, Math.min(size, 100)));
    }

    @PostMapping("/payments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('FINE_COLLECT')")
    public Payment recordOfflinePayment(
            @Valid @RequestBody RecordPaymentRequest req,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        return financeService.recordPayment(req.memberId(), req.amount(), req.method(), idempotencyKey, req.fineId());
    }

    @PostMapping("/payments/sandbox/checkout")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("isAuthenticated()")
    public SandboxCheckoutResponse initiateSandboxCheckout(
            @Valid @RequestBody SandboxCheckoutRequest req,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        var actor = SecurityUtils.requirePrincipal();
        UUID targetMemberId = req.memberId();
        if (targetMemberId == null) {
            targetMemberId = memberRepository.findByUserId(actor.getUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Member profile not found"))
                    .getId();
        }
        return financeService.initiateSandboxCheckout(targetMemberId, req.amount(), idempotencyKey);
    }

    @PostMapping("/payments/webhooks/sandbox")
    public Map<String, Object> sandboxWebhook(
            @RequestBody String rawPayload,
            @RequestHeader(value = "X-LibraryOS-Signature", required = false) String signature
    ) {
        return financeService.processWebhook(rawPayload, signature);
    }

    @PostMapping("/payments/{paymentId}/refund")
    @PreAuthorize("hasAuthority('FINE_WAIVE')")
    public Refund refund(@PathVariable UUID paymentId, @Valid @RequestBody RefundRequest req) {
        return financeService.refundPayment(paymentId, req.amount(), req.reason());
    }

    @GetMapping("/payments/{paymentId}/refunds")
    @PreAuthorize("hasAuthority('FINE_READ')")
    public List<Refund> listRefunds(@PathVariable UUID paymentId) {
        return refundRepository.findByPaymentIdOrderByCreatedAtDesc(paymentId);
    }

    @GetMapping(value = "/payments/{paymentId}/receipt.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasAuthority('FINE_READ')")
    public ResponseEntity<byte[]> receiptPdf(@PathVariable UUID paymentId) {
        byte[] pdf = financeService.generateReceiptPdf(paymentId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=receipt-" + paymentId + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
