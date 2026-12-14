package com.libraryos.seating.service;

import com.libraryos.finance.domain.Payment;
import com.libraryos.finance.domain.PaymentWebhookEvent;
import com.libraryos.finance.domain.Refund;
import com.libraryos.finance.repository.PaymentRepository;
import com.libraryos.finance.repository.PaymentWebhookEventRepository;
import com.libraryos.finance.repository.RefundRepository;
import com.libraryos.finance.service.PaymentGatewayProvider;
import com.libraryos.iam.domain.Role;
import com.libraryos.iam.domain.User;
import com.libraryos.iam.domain.UserRole;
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
import com.libraryos.shared.exception.BusinessException;
import com.libraryos.shared.exception.ConflictException;
import com.libraryos.shared.exception.ResourceNotFoundException;
import com.libraryos.shared.port.OutboxPort;
import com.libraryos.shared.security.SecurityUtils;
import com.libraryos.shared.security.UserPrincipal;
import com.libraryos.shared.util.MoneyUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class StudyMembershipBillingService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final List<Integer> DEFAULT_REMINDER_OFFSETS = List.of(-7, -3, -1, 0, 1, 3, 7);

    private final ShiftDefinitionRepository shiftRepository;
    private final MembershipPlanRepository planRepository;
    private final PricingRuleRepository pricingRuleRepository;
    private final SeatMembershipRepository seatMembershipRepository;
    private final SeatAllocationRepository allocationRepository;
    private final SeatBookingOccurrenceRepository occurrenceRepository;
    private final SeatReservationRepository reservationRepository;
    private final SeatRepository seatRepository;
    private final MembershipInvoiceRepository invoiceRepository;
    private final MembershipInvoiceItemRepository invoiceItemRepository;
    private final MembershipPaymentAllocationRepository paymentAllocationRepository;
    private final MembershipRenewalHistoryRepository renewalHistoryRepository;
    private final MembershipFreezeHistoryRepository freezeHistoryRepository;
    private final ReminderScheduleRepository reminderScheduleRepository;
    private final ReminderDeliveryRepository reminderDeliveryRepository;
    private final LockerAssignmentRepository lockerRepository;
    private final SeatAllocationEngine allocationEngine;
    private final MembershipCardService cardService;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final PaymentRepository paymentRepository;
    private final PaymentWebhookEventRepository webhookEventRepository;
    private final RefundRepository refundRepository;
    private final PaymentGatewayProvider paymentGatewayProvider;
    private final AuditService auditService;
    private final OutboxPort outboxPort;
    private final SeatingRealtimePublisher realtimePublisher;
    private final ObjectMapper objectMapper;

    public StudyMembershipBillingService(
            ShiftDefinitionRepository shiftRepository,
            MembershipPlanRepository planRepository,
            PricingRuleRepository pricingRuleRepository,
            SeatMembershipRepository seatMembershipRepository,
            SeatAllocationRepository allocationRepository,
            SeatBookingOccurrenceRepository occurrenceRepository,
            SeatReservationRepository reservationRepository,
            SeatRepository seatRepository,
            MembershipInvoiceRepository invoiceRepository,
            MembershipInvoiceItemRepository invoiceItemRepository,
            MembershipPaymentAllocationRepository paymentAllocationRepository,
            MembershipRenewalHistoryRepository renewalHistoryRepository,
            MembershipFreezeHistoryRepository freezeHistoryRepository,
            ReminderScheduleRepository reminderScheduleRepository,
            ReminderDeliveryRepository reminderDeliveryRepository,
            LockerAssignmentRepository lockerRepository,
            SeatAllocationEngine allocationEngine,
            MembershipCardService cardService,
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserRoleRepository userRoleRepository,
            MemberRepository memberRepository,
            PasswordEncoder passwordEncoder,
            PaymentRepository paymentRepository,
            PaymentWebhookEventRepository webhookEventRepository,
            RefundRepository refundRepository,
            PaymentGatewayProvider paymentGatewayProvider,
            AuditService auditService,
            OutboxPort outboxPort,
            SeatingRealtimePublisher realtimePublisher,
            ObjectMapper objectMapper
    ) {
        this.shiftRepository = shiftRepository;
        this.planRepository = planRepository;
        this.pricingRuleRepository = pricingRuleRepository;
        this.seatMembershipRepository = seatMembershipRepository;
        this.allocationRepository = allocationRepository;
        this.occurrenceRepository = occurrenceRepository;
        this.reservationRepository = reservationRepository;
        this.seatRepository = seatRepository;
        this.invoiceRepository = invoiceRepository;
        this.invoiceItemRepository = invoiceItemRepository;
        this.paymentAllocationRepository = paymentAllocationRepository;
        this.renewalHistoryRepository = renewalHistoryRepository;
        this.freezeHistoryRepository = freezeHistoryRepository;
        this.reminderScheduleRepository = reminderScheduleRepository;
        this.reminderDeliveryRepository = reminderDeliveryRepository;
        this.lockerRepository = lockerRepository;
        this.allocationEngine = allocationEngine;
        this.cardService = cardService;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.memberRepository = memberRepository;
        this.passwordEncoder = passwordEncoder;
        this.paymentRepository = paymentRepository;
        this.webhookEventRepository = webhookEventRepository;
        this.refundRepository = refundRepository;
        this.paymentGatewayProvider = paymentGatewayProvider;
        this.auditService = auditService;
        this.outboxPort = outboxPort;
        this.realtimePublisher = realtimePublisher;
        this.objectMapper = objectMapper;
    }

    public List<ShiftDefinition> listShifts() {
        return shiftRepository.findByInstitutionIdAndIsActiveTrueOrderByStartTimeAsc(
                SecurityUtils.requirePrincipal().getInstitutionId());
    }

    @Transactional
    public ShiftDefinition createShift(CreateShiftRequest req) {
        UserPrincipal p = SecurityUtils.requirePrincipal();
        shiftRepository.findByInstitutionIdAndCode(p.getInstitutionId(), req.code().trim().toUpperCase())
                .ifPresent(s -> { throw new ConflictException("SHIFT_EXISTS", "Shift code already exists"); });
        ShiftDefinition shift = new ShiftDefinition();
        shift.setInstitutionId(p.getInstitutionId());
        shift.setBranchId(req.branchId());
        shift.setCode(req.code().trim().toUpperCase());
        shift.setName(req.name().trim());
        shift.setStartTime(req.startTime());
        shift.setEndTime(req.endTime());
        shift.setCrossesMidnight(req.crossesMidnight() || !req.endTime().isAfter(req.startTime()));
        shift.setFullDay(req.isFullDay());
        return shiftRepository.save(shift);
    }

    public List<MembershipPlan> listPlans() {
        return planRepository.findByInstitutionIdAndIsActiveTrueOrderByBaseFeeAsc(
                SecurityUtils.requirePrincipal().getInstitutionId());
    }

    @Transactional
    public MembershipPlan createPlan(CreateMembershipPlanRequest req) {
        UserPrincipal p = SecurityUtils.requirePrincipal();
        planRepository.findByInstitutionIdAndCode(p.getInstitutionId(), req.code().trim().toUpperCase())
                .ifPresent(pl -> { throw new ConflictException("PLAN_EXISTS", "Membership plan code already exists"); });

        MembershipPlan plan = new MembershipPlan();
        plan.setInstitutionId(p.getInstitutionId());
        plan.setCode(req.code().trim().toUpperCase());
        plan.setName(req.name().trim());
        plan.setDurationType(req.durationType());
        plan.setDurationDays(req.durationDays());
        plan.setDurationHours(req.durationHours());
        plan.setSeatMode(req.seatMode());
        plan.setShiftId(req.shiftId());
        plan.setSeatTypeId(req.seatTypeId());
        plan.setBaseFee(MoneyUtils.scale(req.baseFee()));
        plan.setJoiningFee(MoneyUtils.scale(req.joiningFee()));
        plan.setSecurityDeposit(MoneyUtils.scale(req.securityDeposit()));
        plan.setTaxPercent(MoneyUtils.scale(req.taxPercent()));
        plan.setGraceDays(req.graceDays());
        plan.setIncludesLocker(req.includesLocker());
        plan.setAutoReleaseOnOverdue(req.autoReleaseOnOverdue());
        return planRepository.save(plan);
    }

    /**
     * Registers a study member directly from a selected seat on the floor plan, creates pricing snapshot,
     * allocates the seat, issues an invoice & optional immediate payment, and generates an opaque QR card.
     */
    @Transactional
    public Map<String, Object> registerAndAssign(RegisterAndAssignMemberRequest req) {
        UserPrincipal operator = SecurityUtils.requirePrincipal();
        SecurityUtils.assertBranchOrAdminAccess(req.branchId());

        if (userRepository.existsByEmailIgnoreCase(req.email().trim())) {
            throw new ConflictException("DUPLICATE_EMAIL", "A member account with this email already exists");
        }

        MembershipPlan plan = planRepository.findById(req.planId())
                .orElseThrow(() -> new ResourceNotFoundException("Membership plan not found"));
        SecurityUtils.assertInstitutionAccess(plan.getInstitutionId());

        // 1. Provision User + Member record
        User user = new User();
        user.setInstitutionId(operator.getInstitutionId());
        user.setPrimaryBranchId(req.branchId());
        user.setEmail(req.email().trim().toLowerCase());
        user.setFullName(req.fullName().trim());
        user.setPhone(req.phone().trim());
        user.setPasswordHash(passwordEncoder.encode("Study@" + UUID.randomUUID().toString().substring(0, 8)));
        user.setStatus("ACTIVE");
        user.setEmailVerified(true);
        User savedUser = userRepository.save(user);

        Role studentRole = roleRepository.findByCode("STUDENT")
                .orElseThrow(() -> new ResourceNotFoundException("STUDENT role missing"));
        UserRole ur = new UserRole();
        ur.setUserId(savedUser.getId());
        ur.setRole(studentRole);
        ur.setBranchId(req.branchId());
        userRoleRepository.save(ur);

        Member member = new Member();
        member.setUserId(savedUser.getId());
        member.setInstitutionId(operator.getInstitutionId());
        member.setBranchId(req.branchId());
        member.setMemberCode("MEM-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        member.setMemberType(req.memberType() != null && !req.memberType().isBlank() ? req.memberType() : "STUDENT");
        member.setQrToken("USRQR-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        member.setStatus("ACTIVE");
        member.setAddress(req.address());
        member.setGuardianOrFacultyRef(req.emergencyContact());
        Member savedMember = memberRepository.save(member);

        // 2. Agreed pricing snapshot (immune to future plan fee edits)
        PricingBreakdown pricing = calculatePricing(plan, req.promoCode(), true);
        Instant startAt = req.startAt() != null ? req.startAt() : Instant.now();
        Instant endAt = plan.getDurationHours() != null && "HOURLY".equals(plan.getDurationType())
                ? startAt.plus(plan.getDurationHours(), ChronoUnit.HOURS)
                : startAt.plus(plan.getDurationDays(), ChronoUnit.DAYS);

        UUID effectiveShiftId = req.shiftId() != null ? req.shiftId() : plan.getShiftId();
        SeatMembership membership = new SeatMembership();
        membership.setInstitutionId(operator.getInstitutionId());
        membership.setBranchId(req.branchId());
        membership.setMemberId(savedMember.getId());
        membership.setPlanId(plan.getId());
        membership.setSeatId(req.seatId());
        membership.setShiftId(effectiveShiftId);
        membership.setLockerNumber(req.lockerNumber());
        membership.setStatus("ACTIVE");
        membership.setStartAt(startAt);
        membership.setEndAt(endAt);
        membership.setGraceUntil(endAt.plus(plan.getGraceDays(), ChronoUnit.DAYS));
        membership.setAgreedBaseFee(pricing.baseFee());
        membership.setAgreedJoiningFee(pricing.joiningFee());
        membership.setAgreedDeposit(pricing.deposit());
        membership.setAgreedDiscount(pricing.discount());
        membership.setAgreedTax(pricing.tax());
        membership.setAgreedTotalFee(pricing.total());
        membership.setNotes(req.notes());
        membership.setCreatedBy(operator.getUserId());
        SeatMembership savedMembership = seatMembershipRepository.save(membership);

        if (req.lockerNumber() != null && !req.lockerNumber().isBlank()) {
            LockerAssignment la = new LockerAssignment();
            la.setBranchId(req.branchId());
            la.setLockerCode(req.lockerNumber().trim().toUpperCase());
            la.setMemberId(savedMember.getId());
            la.setSeatMembershipId(savedMembership.getId());
            lockerRepository.save(la);
        }

        // 3. Allocate seat atomically if fixed/selected
        SeatAllocation allocation = null;
        if (req.seatId() != null) {
            allocation = allocationEngine.assignSeat(req.seatId(), new AssignSeatRequest(
                    savedMember.getId(),
                    savedMembership.getId(),
                    effectiveShiftId,
                    plan.getDurationType(),
                    startAt,
                    endAt
            ));
        }

        // 4. Create invoice + items
        MembershipInvoice invoice = createInvoiceForMembership(savedMembership, pricing, plan.getName(), startAt, endAt);

        // 5. Optional immediate payment
        Payment payment = null;
        if (req.initialPaymentAmount() != null && req.initialPaymentAmount().compareTo(BigDecimal.ZERO) > 0) {
            String idem = req.idempotencyKey() != null && !req.idempotencyKey().isBlank()
                    ? req.idempotencyKey()
                    : "reg-" + savedMembership.getId();
            payment = collectPayment(new CollectPaymentRequest(
                    invoice.getId(),
                    req.initialPaymentAmount(),
                    req.paymentMethod() != null ? req.paymentMethod() : "CASH",
                    idem,
                    "Initial registration payment"
            ));
        }

        // 6. Issue opaque QR membership card
        MembershipCard card = cardService.issueCard(savedMembership.getId(), operator.getUserId());

        Map<String, Object> result = new HashMap<>();
        result.put("member", savedMember);
        result.put("membership", savedMembership);
        result.put("allocation", allocation);
        result.put("invoice", invoice);
        result.put("payment", payment);
        result.put("card", card);
        return result;
    }

    @Transactional
    public Payment collectPayment(CollectPaymentRequest req) {
        UserPrincipal operator = SecurityUtils.requirePrincipal();
        Optional<Payment> existing = paymentRepository.findByIdempotencyKey(req.idempotencyKey());
        if (existing.isPresent()) {
            return existing.get();
        }

        MembershipInvoice invoice = invoiceRepository.findByIdForUpdate(req.invoiceId())
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        SecurityUtils.assertInstitutionAccess(invoice.getInstitutionId());
        SecurityUtils.assertBranchOrAdminAccess(invoice.getBranchId());

        if ("PAID".equals(invoice.getStatus()) || "CANCELLED".equals(invoice.getStatus()) || "WAIVED".equals(invoice.getStatus())) {
            throw new ConflictException("INVOICE_CLOSED", "Invoice is already settled or closed (" + invoice.getStatus() + ")");
        }

        BigDecimal outstanding = invoice.getOutstanding();
        BigDecimal payAmount = MoneyUtils.scale(req.amount());
        if (payAmount.compareTo(outstanding) > 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "OVERPAYMENT",
                    "Payment amount (" + payAmount + ") exceeds outstanding balance (" + outstanding + ")");
        }

        Payment payment = new Payment();
        payment.setInstitutionId(invoice.getInstitutionId());
        payment.setMemberId(invoice.getMemberId());
        payment.setAmount(payAmount);
        payment.setCurrency(invoice.getCurrency());
        payment.setMethod(req.method().toUpperCase());
        payment.setProvider("MANUAL".equalsIgnoreCase(req.method()) || "CASH".equalsIgnoreCase(req.method())
                || "UPI".equalsIgnoreCase(req.method()) || "BANK_TRANSFER".equalsIgnoreCase(req.method())
                ? "OFFLINE" : paymentGatewayProvider.getProviderName());
        payment.setIdempotencyKey(req.idempotencyKey());
        payment.setStatus("SUCCEEDED");
        payment.setReceiptNumber("MREC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        payment.setRecordedBy(operator.getUserId());
        payment.setPaidAt(Instant.now());
        Payment savedPayment = paymentRepository.save(payment);

        MembershipPaymentAllocation alloc = new MembershipPaymentAllocation();
        alloc.setPaymentId(savedPayment.getId());
        alloc.setInvoiceId(invoice.getId());
        alloc.setAllocatedAmount(payAmount);
        paymentAllocationRepository.save(alloc);

        invoice.setPaidAmount(MoneyUtils.scale(invoice.getPaidAmount().add(payAmount)));
        invoice.setStatus(invoice.getOutstanding().compareTo(BigDecimal.ZERO) == 0 ? "PAID" : "PARTIALLY_PAID");
        invoice.setUpdatedAt(Instant.now());
        invoiceRepository.save(invoice);

        auditService.log("MEMBERSHIP_PAYMENT_COLLECTED", "MembershipInvoice", invoice.getId().toString(),
                Map.of("amount", payAmount, "method", payment.getMethod(), "receipt", savedPayment.getReceiptNumber()));
        outboxPort.publish(invoice.getInstitutionId(), "MembershipPayment", savedPayment.getId().toString(),
                "MEMBERSHIP_PAYMENT_COMPLETED", "mpay-" + savedPayment.getId(),
                Map.of("invoiceNumber", invoice.getInvoiceNumber(), "amount", payAmount, "receipt", savedPayment.getReceiptNumber()));
        realtimePublisher.publishBranchEvent(invoice.getBranchId(), "PAYMENT_RECORDED", null, null, invoice.getStatus());
        return savedPayment;
    }

    @Transactional
    public Map<String, Object> createOnlineOrder(UUID invoiceId, BigDecimal amount, String idempotencyKey) {
        MembershipInvoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        SecurityUtils.assertInstitutionAccess(invoice.getInstitutionId());
        BigDecimal requested = MoneyUtils.scale(amount);
        if (requested.compareTo(invoice.getOutstanding()) > 0 || requested.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_AMOUNT", "Invalid online payment amount");
        }
        Optional<Payment> existing = paymentRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            Payment p = existing.get();
            return Map.of("payment", p, "providerOrderId", p.getProviderOrderId());
        }

        Payment payment = new Payment();
        payment.setInstitutionId(invoice.getInstitutionId());
        payment.setMemberId(invoice.getMemberId());
        payment.setAmount(requested);
        payment.setCurrency(invoice.getCurrency());
        payment.setMethod("CARD");
        payment.setProvider(paymentGatewayProvider.getProviderName());
        payment.setIdempotencyKey(idempotencyKey);
        payment.setStatus("PENDING");
        payment.setReceiptNumber("MREC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        payment = paymentRepository.save(payment);

        PaymentGatewayProvider.GatewayOrderResult order = paymentGatewayProvider.createOrder(
                payment.getId(), requested, invoice.getCurrency(), payment.getReceiptNumber());
        payment.setProviderOrderId(order.providerOrderId());
        payment = paymentRepository.save(payment);

        // Store pending allocation target inside audit so webhook knows invoiceId deterministically
        auditService.log("MEMBERSHIP_ONLINE_ORDER_CREATED", "MembershipInvoice", invoiceId.toString(),
                Map.of("paymentId", payment.getId().toString(), "providerOrderId", order.providerOrderId()));
        return Map.of("payment", payment, "providerOrderId", order.providerOrderId(), "invoiceId", invoiceId, "checkoutHint", order.checkoutHint());
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> processWebhook(String rawPayload, String signatureHeader) {
        boolean sigValid = paymentGatewayProvider.verifyWebhookSignature(rawPayload, signatureHeader);
        Map<String, Object> body;
        try {
            body = objectMapper.readValue(rawPayload, Map.class);
        } catch (Exception e) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_WEBHOOK_JSON", "Malformed webhook JSON payload");
        }

        String eventId = String.valueOf(body.getOrDefault("eventId", ""));
        if (eventId.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "MISSING_EVENT_ID", "Webhook eventId is required");
        }
        if (webhookEventRepository.existsByEventId(eventId)) {
            return Map.of("status", "DUPLICATE_IGNORED", "eventId", eventId);
        }

        PaymentWebhookEvent evt = new PaymentWebhookEvent();
        evt.setProvider(paymentGatewayProvider.getProviderName());
        evt.setEventId(eventId);
        evt.setSignatureValid(sigValid);
        evt.setPayload(body);
        webhookEventRepository.save(evt);

        if (!sigValid) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_WEBHOOK_SIGNATURE", "Webhook signature verification failed");
        }

        String providerOrderId = String.valueOf(body.get("providerOrderId"));
        UUID invoiceId = UUID.fromString(String.valueOf(body.get("invoiceId")));
        String providerPaymentId = String.valueOf(body.getOrDefault("providerPaymentId", "pay_sbx_" + UUID.randomUUID().toString().substring(0, 8)));

        Payment payment = paymentRepository.findByProviderOrderId(providerOrderId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment order not found"));
        if (!"SUCCEEDED".equals(payment.getStatus())) {
            MembershipInvoice invoice = invoiceRepository.findByIdForUpdate(invoiceId)
                    .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
            payment.setStatus("SUCCEEDED");
            payment.setProviderPaymentId(providerPaymentId);
            payment.setPaidAt(Instant.now());
            paymentRepository.save(payment);

            MembershipPaymentAllocation alloc = new MembershipPaymentAllocation();
            alloc.setPaymentId(payment.getId());
            alloc.setInvoiceId(invoice.getId());
            alloc.setAllocatedAmount(payment.getAmount());
            paymentAllocationRepository.save(alloc);

            invoice.setPaidAmount(MoneyUtils.scale(invoice.getPaidAmount().add(payment.getAmount())));
            invoice.setStatus(invoice.getOutstanding().compareTo(BigDecimal.ZERO) == 0 ? "PAID" : "PARTIALLY_PAID");
            invoice.setUpdatedAt(Instant.now());
            invoiceRepository.save(invoice);

            realtimePublisher.publishBranchEvent(invoice.getBranchId(), "PAYMENT_RECORDED", null, null, invoice.getStatus());
        }
        return Map.of("status", "PROCESSED", "eventId", eventId);
    }

    @Transactional
    public Refund refundMembershipPayment(UUID paymentId, BigDecimal amount, String reason) {
        UserPrincipal operator = SecurityUtils.requirePrincipal();
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        SecurityUtils.assertInstitutionAccess(payment.getInstitutionId());
        if (!"SUCCEEDED".equals(payment.getStatus()) && !"PARTIALLY_REFUNDED".equals(payment.getStatus())) {
            throw new ConflictException("PAYMENT_NOT_REFUNDABLE", "Payment status cannot be refunded");
        }
        BigDecimal alreadyRefunded = MoneyUtils.scale(refundRepository.sumRefundedForPayment(paymentId));
        BigDecimal reqAmount = MoneyUtils.scale(amount);
        if (alreadyRefunded.add(reqAmount).compareTo(payment.getAmount()) > 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "REFUND_EXCEEDS_PAYMENT", "Refund exceeds original payment amount");
        }

        Refund refund = new Refund();
        refund.setPaymentId(paymentId);
        refund.setAmount(reqAmount);
        refund.setReason(reason);
        refund.setProcessedBy(operator.getUserId());
        Refund saved = refundRepository.save(refund);

        payment.setStatus(alreadyRefunded.add(reqAmount).compareTo(payment.getAmount()) == 0 ? "REFUNDED" : "PARTIALLY_REFUNDED");
        paymentRepository.save(payment);

        auditService.log("MEMBERSHIP_PAYMENT_REFUNDED", "Payment", paymentId.toString(),
                Map.of("amount", reqAmount, "reason", reason));
        return saved;
    }

    @Transactional
    public MembershipInvoice renewMembership(UUID membershipId, RenewMembershipRequest req) {
        UserPrincipal operator = SecurityUtils.requirePrincipal();
        SeatMembership membership = seatMembershipRepository.findByIdForUpdate(membershipId)
                .orElseThrow(() -> new ResourceNotFoundException("Seat membership not found"));
        SecurityUtils.assertInstitutionAccess(membership.getInstitutionId());
        SecurityUtils.assertBranchOrAdminAccess(membership.getBranchId());

        MembershipPlan plan = planRepository.findById(membership.getPlanId())
                .orElseThrow(() -> new ResourceNotFoundException("Plan not found"));

        Instant baseEnd = membership.getEndAt().isAfter(Instant.now()) ? membership.getEndAt() : Instant.now();
        int addDays = plan.getDurationDays() * req.cycles();
        Instant newEnd = baseEnd.plus(addDays, ChronoUnit.DAYS);

        // Verify no future reservation by another member conflicts with the renewal window!
        if (membership.getSeatId() != null) {
            List<SeatReservation> conflicts = reservationRepository.findConflictingReservations(membership.getSeatId(), baseEnd, newEnd)
                    .stream().filter(r -> !r.getMemberId().equals(membership.getMemberId())).toList();
            if (!conflicts.isEmpty()) {
                throw new ConflictException("RENEWAL_RESERVATION_CONFLICT",
                        "Cannot renew on this seat because another member holds a reservation in the renewal period");
            }
        }

        PricingBreakdown pricing = calculatePricing(plan, req.promoCode(), false);
        BigDecimal totalRenewal = pricing.total().multiply(BigDecimal.valueOf(req.cycles()));

        MembershipRenewalHistory hist = new MembershipRenewalHistory();
        hist.setSeatMembershipId(membership.getId());
        hist.setPreviousEndAt(membership.getEndAt());
        hist.setNewEndAt(newEnd);
        hist.setRenewalFee(totalRenewal);
        hist.setRenewedBy(operator.getUserId());
        renewalHistoryRepository.save(hist);

        membership.setEndAt(newEnd);
        membership.setGraceUntil(newEnd.plus(plan.getGraceDays(), ChronoUnit.DAYS));
        membership.setStatus("ACTIVE");
        membership.setUpdatedAt(Instant.now());
        seatMembershipRepository.save(membership);

        if (membership.getSeatId() != null) {
            // Extend existing allocation or reallocate renewal window
            allocationEngine.assignSeat(membership.getSeatId(), new AssignSeatRequest(
                    membership.getMemberId(), membership.getId(), membership.getShiftId(),
                    "RENEWAL", baseEnd, newEnd));
        }

        MembershipInvoice invoice = createInvoiceForMembership(membership,
                new PricingBreakdown(
                        pricing.baseFee().multiply(BigDecimal.valueOf(req.cycles())),
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        pricing.discount().multiply(BigDecimal.valueOf(req.cycles())),
                        pricing.tax().multiply(BigDecimal.valueOf(req.cycles())),
                        totalRenewal),
                "Renewal (" + req.cycles() + "x) — " + plan.getName(), baseEnd, newEnd);

        if (req.paidAmount() != null && req.paidAmount().compareTo(BigDecimal.ZERO) > 0) {
            collectPayment(new CollectPaymentRequest(
                    invoice.getId(),
                    req.paidAmount(),
                    req.paymentMethod() != null ? req.paymentMethod() : "CASH",
                    req.idempotencyKey() != null && !req.idempotencyKey().isBlank()
                            ? req.idempotencyKey() : "renew-" + invoice.getId(),
                    "Renewal payment"
            ));
        }

        realtimePublisher.publishBranchEvent(membership.getBranchId(), "MEMBERSHIP_RENEWED", membership.getSeatId(), null, "ACTIVE");
        return invoice;
    }

    @Transactional
    public SeatMembership applyLifecycleAction(UUID membershipId, FreezeActionRequest req) {
        UserPrincipal operator = SecurityUtils.requirePrincipal();
        SeatMembership m = seatMembershipRepository.findByIdForUpdate(membershipId)
                .orElseThrow(() -> new ResourceNotFoundException("Seat membership not found"));
        SecurityUtils.assertInstitutionAccess(m.getInstitutionId());
        SecurityUtils.assertBranchOrAdminAccess(m.getBranchId());

        String action = req.action().toUpperCase();
        int extendedDays = 0;
        switch (action) {
            case "FREEZE" -> {
                m.setStatus("FROZEN");
                m.setFrozenAt(Instant.now());
            }
            case "UNFREEZE", "REACTIVATE" -> {
                if (req.extendDays() > 0) {
                    extendedDays = req.extendDays();
                    m.setEndAt(m.getEndAt().plus(extendedDays, ChronoUnit.DAYS));
                }
                m.setFrozenAt(null);
                m.setStatus("ACTIVE");
            }
            case "SUSPEND" -> m.setStatus("SUSPENDED");
            case "CANCEL" -> {
                m.setStatus("CANCELLED");
                if (m.getSeatId() != null) {
                    allocationEngine.releaseSeat(m.getSeatId(), "Membership cancelled: " + req.reason());
                }
            }
            default -> throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_ACTION", "Unsupported lifecycle action: " + action);
        }
        m.setUpdatedAt(Instant.now());
        SeatMembership saved = seatMembershipRepository.save(m);

        MembershipFreezeHistory fh = new MembershipFreezeHistory();
        fh.setSeatMembershipId(saved.getId());
        fh.setAction(action);
        fh.setReason(req.reason());
        fh.setDaysExtended(extendedDays);
        fh.setPerformedBy(operator.getUserId());
        freezeHistoryRepository.save(fh);

        auditService.log("SEAT_MEMBERSHIP_" + action, "SeatMembership", saved.getId().toString(),
                Map.of("reason", req.reason() != null ? req.reason() : "", "extendedDays", extendedDays));
        return saved;
    }

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void processExpiryAndReminders() {
        Instant now = Instant.now();
        // 1. Flag memberships expiring within 7 days
        for (SeatMembership m : seatMembershipRepository.findExpiringSoonCandidates(now, now.plus(7, ChronoUnit.DAYS))) {
            m.setStatus("EXPIRING_SOON");
            m.setUpdatedAt(now);
            seatMembershipRepository.save(m);
        }

        // 2. Expire overdue memberships (never auto-release seat unless plan explicitly permits it)
        for (SeatMembership m : seatMembershipRepository.findExpiredCandidates(now)) {
            m.setStatus("EXPIRED");
            m.setUpdatedAt(now);
            seatMembershipRepository.save(m);

            MembershipPlan plan = planRepository.findById(m.getPlanId()).orElse(null);
            if (plan != null && plan.isAutoReleaseOnOverdue() && m.getSeatId() != null) {
                for (SeatAllocation a : allocationRepository.findBySeatMembershipIdAndStatus(m.getId(), "ACTIVE")) {
                    a.setStatus("EXPIRED");
                    a.setReleasedAt(now);
                    allocationRepository.save(a);
                    occurrenceRepository.cancelByAllocationId(a.getId());
                }
            }
            realtimePublisher.publishBranchEvent(m.getBranchId(), "MEMBERSHIP_EXPIRED", m.getSeatId(), null, "EXPIRED");
        }

        // 3. Automated fee deadline reminders (7, 3, 1, 0 before and +1, +3, +7 after deadline)
        List<MembershipInvoice> openInvoices = invoiceRepository.findByStatusIn(List.of("UNPAID", "PARTIALLY_PAID"));
        for (MembershipInvoice inv : openInvoices) {
            long daysDiff = ChronoUnit.DAYS.between(
                    inv.getDueAt().atZone(ZoneOffset.UTC).toLocalDate(),
                    now.atZone(ZoneOffset.UTC).toLocalDate());
            List<ReminderSchedule> schedules = reminderScheduleRepository.findByInstitutionIdAndIsActiveTrueOrderByOffsetDaysAsc(inv.getInstitutionId());
            List<Integer> offsets = schedules.isEmpty()
                    ? DEFAULT_REMINDER_OFFSETS
                    : schedules.stream().map(ReminderSchedule::getOffsetDays).distinct().toList();

            if (offsets.contains((int) daysDiff)) {
                dispatchReminderForInvoice(inv, null, "EMAIL", "auto-" + inv.getId() + "-d" + daysDiff);
            }
        }
    }

    @Transactional
    public List<ReminderDelivery> sendManualReminders(SendRemindersRequest req) {
        UserPrincipal operator = SecurityUtils.requirePrincipal();
        List<ReminderDelivery> sent = new ArrayList<>();
        List<MembershipInvoice> targets = req.invoiceIds() != null && !req.invoiceIds().isEmpty()
                ? invoiceRepository.findAllById(req.invoiceIds())
                : invoiceRepository.findByStatusIn(List.of("UNPAID", "PARTIALLY_PAID")).stream()
                .filter(i -> i.getInstitutionId().equals(operator.getInstitutionId()))
                .toList();

        for (MembershipInvoice inv : targets) {
            SecurityUtils.assertInstitutionAccess(inv.getInstitutionId());
            SecurityUtils.assertBranchOrAdminAccess(inv.getBranchId());
            if ("PAID".equals(inv.getStatus()) || "CANCELLED".equals(inv.getStatus())) {
                continue;
            }
            String key = "manual-" + inv.getId() + "-" + LocalDate.now() + "-" + req.channel().toUpperCase();
            sent.add(dispatchReminderForInvoice(inv, null, req.channel().toUpperCase(), key));
        }
        return sent;
    }

    private ReminderDelivery dispatchReminderForInvoice(MembershipInvoice inv, UUID scheduleId, String channel, String dedupKey) {
        if (reminderDeliveryRepository.existsByDedupKey(dedupKey)) {
            return reminderDeliveryRepository.findByInvoiceIdOrderBySentAtDesc(inv.getId()).get(0);
        }
        ReminderDelivery rd = new ReminderDelivery();
        rd.setInvoiceId(inv.getId());
        rd.setScheduleId(scheduleId);
        rd.setDedupKey(dedupKey);
        rd.setChannel(channel);
        rd.setStatus("SENT");
        ReminderDelivery saved = reminderDeliveryRepository.save(rd);

        outboxPort.publish(inv.getInstitutionId(), "FeeReminder", inv.getId().toString(),
                "FEE_REMINDER_DUE", dedupKey,
                Map.of(
                        "invoiceNumber", inv.getInvoiceNumber(),
                        "memberId", inv.getMemberId().toString(),
                        "outstandingAmount", inv.getOutstanding(),
                        "dueAt", inv.getDueAt().toString(),
                        "channel", channel
                ));
        return saved;
    }

    private MembershipInvoice createInvoiceForMembership(SeatMembership sm, PricingBreakdown pricing,
                                                         String label, Instant startAt, Instant endAt) {
        MembershipInvoice inv = new MembershipInvoice();
        inv.setInstitutionId(sm.getInstitutionId());
        inv.setBranchId(sm.getBranchId());
        inv.setMemberId(sm.getMemberId());
        inv.setSeatMembershipId(sm.getId());
        inv.setInvoiceNumber("MINV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        inv.setBillingPeriodStart(startAt.atZone(ZoneOffset.UTC).toLocalDate());
        inv.setBillingPeriodEnd(endAt.atZone(ZoneOffset.UTC).toLocalDate());
        inv.setSubtotal(pricing.baseFee().add(pricing.joiningFee()).add(pricing.deposit()));
        inv.setDiscountAmount(pricing.discount());
        inv.setTaxAmount(pricing.tax());
        inv.setTotalAmount(pricing.total());
        inv.setDueAt(startAt.plus(3, ChronoUnit.DAYS));
        inv.setStatus(pricing.total().compareTo(BigDecimal.ZERO) == 0 ? "PAID" : "UNPAID");
        MembershipInvoice saved = invoiceRepository.save(inv);

        MembershipInvoiceItem item = new MembershipInvoiceItem();
        item.setInvoiceId(saved.getId());
        item.setDescription(label);
        item.setQuantity(1);
        item.setUnitAmount(pricing.baseFee());
        item.setTotalAmount(pricing.baseFee());
        invoiceItemRepository.save(item);
        return saved;
    }

    public PricingBreakdown calculatePricing(MembershipPlan plan, String promoCode, boolean includeOneTimeFees) {
        BigDecimal base = MoneyUtils.scale(plan.getBaseFee());
        BigDecimal joining = includeOneTimeFees ? MoneyUtils.scale(plan.getJoiningFee()) : BigDecimal.ZERO;
        BigDecimal deposit = includeOneTimeFees ? MoneyUtils.scale(plan.getSecurityDeposit()) : BigDecimal.ZERO;
        BigDecimal discount = BigDecimal.ZERO;

        if (promoCode != null && !promoCode.isBlank()) {
            Optional<PricingRule> ruleOpt = pricingRuleRepository.findByCodeIgnoreCaseAndIsActiveTrue(promoCode.trim());
            if (ruleOpt.isPresent()) {
                PricingRule rule = ruleOpt.get();
                if (rule.getDiscountPercent().compareTo(BigDecimal.ZERO) > 0) {
                    discount = base.multiply(rule.getDiscountPercent()).divide(HUNDRED, 2, RoundingMode.HALF_UP);
                } else {
                    discount = MoneyUtils.min(base, rule.getFlatAmount());
                }
            }
        }
        BigDecimal taxable = base.add(joining).subtract(discount).max(BigDecimal.ZERO);
        BigDecimal tax = taxable.multiply(plan.getTaxPercent()).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal total = MoneyUtils.scale(taxable.add(tax).add(deposit));
        return new PricingBreakdown(base, joining, deposit, MoneyUtils.scale(discount), MoneyUtils.scale(tax), total);
    }

    public record PricingBreakdown(BigDecimal baseFee, BigDecimal joiningFee, BigDecimal deposit,
                                   BigDecimal discount, BigDecimal tax, BigDecimal total) {}
}
