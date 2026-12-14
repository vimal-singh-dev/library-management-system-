package com.libraryos.seating.controller;

import com.libraryos.finance.domain.Payment;
import com.libraryos.finance.domain.Refund;
import com.libraryos.membership.domain.Member;
import com.libraryos.membership.repository.MemberRepository;
import com.libraryos.seating.domain.*;
import com.libraryos.seating.dto.SeatingDtos.*;
import com.libraryos.seating.repository.*;
import com.libraryos.seating.service.*;
import com.libraryos.shared.exception.ResourceNotFoundException;
import com.libraryos.shared.security.SecurityUtils;
import com.libraryos.shared.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class SeatingOperationsController {

    private final StudyMembershipBillingService billingService;
    private final AttendanceAndReservationService attendanceService;
    private final MembershipCardService cardService;
    private final SeatingAnalyticsService analyticsService;
    private final SeatMembershipRepository seatMembershipRepository;
    private final SeatReservationRepository reservationRepository;
    private final SeatWaitingListRepository waitingListRepository;
    private final MembershipInvoiceRepository invoiceRepository;
    private final MembershipCardRepository cardRepository;
    private final AttendanceSessionRepository attendanceRepository;
    private final ReminderScheduleRepository reminderScheduleRepository;
    private final ReminderDeliveryRepository reminderDeliveryRepository;
    private final SeatTransferHistoryRepository transferHistoryRepository;
    private final MemberRepository memberRepository;

    public SeatingOperationsController(
            StudyMembershipBillingService billingService,
            AttendanceAndReservationService attendanceService,
            MembershipCardService cardService,
            SeatingAnalyticsService analyticsService,
            SeatMembershipRepository seatMembershipRepository,
            SeatReservationRepository reservationRepository,
            SeatWaitingListRepository waitingListRepository,
            MembershipInvoiceRepository invoiceRepository,
            MembershipCardRepository cardRepository,
            AttendanceSessionRepository attendanceRepository,
            ReminderScheduleRepository reminderScheduleRepository,
            ReminderDeliveryRepository reminderDeliveryRepository,
            SeatTransferHistoryRepository transferHistoryRepository,
            MemberRepository memberRepository
    ) {
        this.billingService = billingService;
        this.attendanceService = attendanceService;
        this.cardService = cardService;
        this.analyticsService = analyticsService;
        this.seatMembershipRepository = seatMembershipRepository;
        this.reservationRepository = reservationRepository;
        this.waitingListRepository = waitingListRepository;
        this.invoiceRepository = invoiceRepository;
        this.cardRepository = cardRepository;
        this.attendanceRepository = attendanceRepository;
        this.reminderScheduleRepository = reminderScheduleRepository;
        this.reminderDeliveryRepository = reminderDeliveryRepository;
        this.transferHistoryRepository = transferHistoryRepository;
        this.memberRepository = memberRepository;
    }

    @GetMapping("/shifts")
    public List<ShiftDefinition> listShifts() {
        return billingService.listShifts();
    }

    @PostMapping("/shifts")
    @PreAuthorize("hasAuthority('MEMBERSHIP_BILLING') or hasAuthority('FLOOR_PLAN_DESIGN')")
    public ShiftDefinition createShift(@Valid @RequestBody CreateShiftRequest req) {
        return billingService.createShift(req);
    }

    @GetMapping("/membership-plans")
    public List<MembershipPlan> listPlans() {
        return billingService.listPlans();
    }

    @PostMapping("/membership-plans")
    @PreAuthorize("hasAuthority('MEMBERSHIP_BILLING')")
    public MembershipPlan createPlan(@Valid @RequestBody CreateMembershipPlanRequest req) {
        return billingService.createPlan(req);
    }

    @GetMapping("/seat-memberships")
    @PreAuthorize("hasAuthority('SEAT_MANAGE') or hasAuthority('MEMBERSHIP_BILLING')")
    public List<SeatMembership> listSeatMemberships(@RequestParam(required = false) UUID branchId) {
        UserPrincipal p = SecurityUtils.requirePrincipal();
        if (branchId != null) {
            SecurityUtils.assertBranchOrAdminAccess(branchId);
            return seatMembershipRepository.findByBranchIdAndStatusInOrderByEndAtAsc(
                    branchId, List.of("PENDING", "ACTIVE", "EXPIRING_SOON", "EXPIRED", "FROZEN", "SUSPENDED"));
        }
        return seatMembershipRepository.findByInstitutionIdOrderByCreatedAtDesc(p.getInstitutionId());
    }

    @GetMapping("/seat-memberships/my")
    public Map<String, Object> myStudyPortal() {
        UserPrincipal p = SecurityUtils.requirePrincipal();
        Member member = memberRepository.findByUserId(p.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Member profile not found"));
        List<SeatMembership> memberships = seatMembershipRepository.findByMemberIdOrderByCreatedAtDesc(member.getId());
        List<MembershipInvoice> invoices = invoiceRepository.findByMemberIdOrderByCreatedAtDesc(member.getId());
        List<MembershipCard> cards = cardRepository.findByMemberIdOrderByIssuedAtDesc(member.getId());
        List<AttendanceSession> attendance = attendanceRepository.findByMemberIdOrderByCheckInAtDesc(member.getId());
        List<SeatReservation> reservations = reservationRepository.findByMemberIdOrderByCreatedAtDesc(member.getId());
        return Map.of(
                "member", member,
                "memberships", memberships,
                "invoices", invoices,
                "cards", cards,
                "attendance", attendance,
                "reservations", reservations
        );
    }

    @PostMapping("/seat-memberships/register-and-assign")
    @PreAuthorize("hasAuthority('SEAT_MANAGE') and hasAuthority('MEMBERSHIP_BILLING')")
    public Map<String, Object> registerAndAssign(@Valid @RequestBody RegisterAndAssignMemberRequest req) {
        return billingService.registerAndAssign(req);
    }

    @PostMapping("/seat-memberships/{id}/renew")
    @PreAuthorize("hasAuthority('MEMBERSHIP_BILLING')")
    public MembershipInvoice renew(@PathVariable UUID id, @Valid @RequestBody RenewMembershipRequest req) {
        return billingService.renewMembership(id, req);
    }

    @PostMapping("/seat-memberships/{id}/lifecycle")
    @PreAuthorize("hasAuthority('SEAT_MANAGE')")
    public SeatMembership lifecycle(@PathVariable UUID id, @Valid @RequestBody FreezeActionRequest req) {
        return billingService.applyLifecycleAction(id, req);
    }

    @GetMapping("/seat-transfers")
    @PreAuthorize("hasAuthority('SEAT_MANAGE')")
    public List<SeatTransferHistory> listTransfers(@RequestParam(required = false) UUID memberId) {
        UserPrincipal p = SecurityUtils.requirePrincipal();
        return memberId != null
                ? transferHistoryRepository.findByMemberIdOrderByTransferredAtDesc(memberId)
                : transferHistoryRepository.findByInstitutionIdOrderByTransferredAtDesc(p.getInstitutionId());
    }

    @GetMapping("/seat-reservations")
    @PreAuthorize("hasAuthority('SEAT_MANAGE')")
    public List<SeatReservation> listReservations(@RequestParam UUID branchId) {
        SecurityUtils.assertBranchOrAdminAccess(branchId);
        return reservationRepository.findByBranchIdOrderByCreatedAtDesc(branchId);
    }

    @PostMapping("/seat-reservations")
    public SeatReservation createReservation(@Valid @RequestBody CreateReservationRequest req) {
        return attendanceService.createReservation(req);
    }

    @PostMapping("/seat-reservations/{id}/cancel")
    public SeatReservation cancelReservation(@PathVariable UUID id) {
        return attendanceService.cancelReservation(id);
    }

    @GetMapping("/seat-reservations/waitlist")
    @PreAuthorize("hasAuthority('SEAT_MANAGE')")
    public List<SeatWaitingList> listWaitlist(@RequestParam UUID branchId) {
        SecurityUtils.assertBranchOrAdminAccess(branchId);
        return waitingListRepository.findByBranchIdAndStatusOrderByQueuedAtAsc(branchId, "WAITING");
    }

    @PostMapping("/seat-reservations/waitlist")
    public SeatWaitingList joinWaitlist(@RequestParam UUID branchId,
                                        @RequestParam(required = false) UUID readingRoomId,
                                        @RequestParam(required = false) UUID preferredSeatId,
                                        @RequestParam(required = false) UUID shiftId,
                                        @RequestParam(required = false) UUID memberId) {
        return attendanceService.joinWaitlist(branchId, readingRoomId, preferredSeatId, shiftId, memberId);
    }

    @GetMapping("/membership-invoices")
    @PreAuthorize("hasAuthority('MEMBERSHIP_BILLING')")
    public List<MembershipInvoice> listInvoices(@RequestParam(required = false) UUID branchId) {
        UserPrincipal p = SecurityUtils.requirePrincipal();
        if (branchId != null) {
            SecurityUtils.assertBranchOrAdminAccess(branchId);
            return invoiceRepository.findByBranchIdOrderByCreatedAtDesc(branchId);
        }
        return invoiceRepository.findAll().stream()
                .filter(i -> i.getInstitutionId().equals(p.getInstitutionId()))
                .toList();
    }

    @PostMapping("/membership-payments")
    @PreAuthorize("hasAuthority('MEMBERSHIP_BILLING')")
    public Payment collectPayment(@Valid @RequestBody CollectPaymentRequest req) {
        return billingService.collectPayment(req);
    }

    @PostMapping("/membership-payments/online-order")
    public Map<String, Object> createOnlineOrder(@RequestParam UUID invoiceId,
                                                 @RequestParam BigDecimal amount,
                                                 @RequestParam String idempotencyKey) {
        return billingService.createOnlineOrder(invoiceId, amount, idempotencyKey);
    }

    @PostMapping("/membership-payments/webhooks/sandbox")
    public Map<String, Object> sandboxWebhook(
            @RequestBody String rawPayload,
            @RequestHeader(value = "X-Signature", required = false) String signature) {
        return billingService.processWebhook(rawPayload, signature);
    }

    @PostMapping("/membership-payments/{paymentId}/refund")
    @PreAuthorize("hasAuthority('MEMBERSHIP_BILLING')")
    public Refund refundPayment(@PathVariable UUID paymentId,
                                @RequestParam BigDecimal amount,
                                @RequestParam String reason) {
        return billingService.refundMembershipPayment(paymentId, amount, reason);
    }

    @GetMapping("/membership-cards")
    @PreAuthorize("hasAuthority('SEAT_MANAGE') or hasAuthority('MEMBERSHIP_BILLING')")
    public List<MembershipCard> listCards() {
        return cardRepository.findByInstitutionIdOrderByIssuedAtDesc(
                SecurityUtils.requirePrincipal().getInstitutionId());
    }

    @PostMapping("/membership-cards")
    @PreAuthorize("hasAuthority('MEMBERSHIP_BILLING')")
    public MembershipCard issueCard(@RequestParam UUID seatMembershipId) {
        return cardService.issueCard(seatMembershipId, SecurityUtils.requirePrincipal().getUserId());
    }

    @PostMapping("/membership-cards/verify")
    @PreAuthorize("hasAuthority('ATTENDANCE_MANAGE') or hasAuthority('SEAT_MANAGE')")
    public Map<String, Object> verifyQr(@RequestParam String qrToken) {
        return cardService.verifyQrToken(qrToken);
    }

    @PostMapping("/membership-cards/{cardId}/revoke")
    @PreAuthorize("hasAuthority('MEMBERSHIP_BILLING')")
    public MembershipCard revokeCard(@PathVariable UUID cardId, @RequestParam String reason) {
        return cardService.revokeCard(cardId, reason);
    }

    @GetMapping("/membership-cards/{cardId}/qr.png")
    public ResponseEntity<byte[]> cardQrPng(@PathVariable UUID cardId) {
        MembershipCard card = cardRepository.findById(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Card not found"));
        SecurityUtils.assertInstitutionAccess(card.getInstitutionId());
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(cardService.renderQrPng(card.getQrToken(), 240));
    }

    @GetMapping("/membership-cards/{cardId}/pdf")
    public ResponseEntity<byte[]> cardPdf(@PathVariable UUID cardId) {
        byte[] pdf = cardService.renderCr80CardPdf(cardId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=membership-card.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @PostMapping("/membership-cards/bulk-pdf")
    @PreAuthorize("hasAuthority('MEMBERSHIP_BILLING')")
    public ResponseEntity<byte[]> bulkCardsPdf(@RequestBody List<UUID> cardIds) {
        byte[] pdf = cardService.renderBulkCardsA4Pdf(cardIds);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=membership-cards-a4.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @PostMapping("/attendance/check-in")
    @PreAuthorize("hasAuthority('ATTENDANCE_MANAGE')")
    public AttendanceSession checkIn(@Valid @RequestBody CheckInRequest req) {
        return attendanceService.checkIn(req);
    }

    @PostMapping("/attendance/check-out")
    @PreAuthorize("hasAuthority('ATTENDANCE_MANAGE')")
    public AttendanceSession checkOut(@Valid @RequestBody CheckOutRequest req) {
        return attendanceService.checkOut(req);
    }

    @GetMapping("/attendance/history")
    @PreAuthorize("hasAuthority('ATTENDANCE_MANAGE')")
    public List<AttendanceSession> attendanceHistory(@RequestParam UUID branchId,
                                                     @RequestParam(required = false) Instant from,
                                                     @RequestParam(required = false) Instant to) {
        SecurityUtils.assertBranchOrAdminAccess(branchId);
        Instant end = to != null ? to : Instant.now();
        Instant start = from != null ? from : end.minus(7, ChronoUnit.DAYS);
        return attendanceRepository.findByBranchIdAndCheckInAtBetweenOrderByCheckInAtDesc(branchId, start, end);
    }

    @PostMapping("/attendance/{sessionId}/correct")
    @PreAuthorize("hasAuthority('ATTENDANCE_MANAGE')")
    public AttendanceSession correctAttendance(@PathVariable UUID sessionId,
                                               @Valid @RequestBody AttendanceCorrectionRequest req) {
        return attendanceService.correctAttendance(sessionId, req);
    }

    @GetMapping("/fee-reminders/schedules")
    @PreAuthorize("hasAuthority('MEMBERSHIP_BILLING')")
    public List<ReminderSchedule> reminderSchedules() {
        return reminderScheduleRepository.findByInstitutionIdOrderByOffsetDaysAsc(
                SecurityUtils.requirePrincipal().getInstitutionId());
    }

    @GetMapping("/fee-reminders/deliveries")
    @PreAuthorize("hasAuthority('MEMBERSHIP_BILLING')")
    public List<ReminderDelivery> reminderDeliveries() {
        return reminderDeliveryRepository.findTop100ByOrderBySentAtDesc();
    }

    @PostMapping("/fee-reminders/send")
    @PreAuthorize("hasAuthority('MEMBERSHIP_BILLING')")
    public List<ReminderDelivery> sendReminders(@Valid @RequestBody SendRemindersRequest req) {
        return billingService.sendManualReminders(req);
    }

    @GetMapping("/analytics/occupancy")
    @PreAuthorize("hasAuthority('SEAT_MANAGE') or hasAuthority('MEMBERSHIP_BILLING')")
    public Map<String, Object> occupancyAnalytics(@RequestParam(required = false) UUID branchId) {
        return analyticsService.getOccupancyAnalytics(branchId);
    }

    @GetMapping("/analytics/membership-revenue")
    @PreAuthorize("hasAuthority('MEMBERSHIP_BILLING')")
    public Map<String, Object> revenueAnalytics(@RequestParam(required = false) UUID branchId) {
        return analyticsService.getMembershipRevenueAnalytics(branchId);
    }
}
