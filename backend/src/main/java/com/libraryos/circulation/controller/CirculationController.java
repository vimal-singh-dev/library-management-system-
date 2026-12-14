package com.libraryos.circulation.controller;

import com.libraryos.circulation.domain.BorrowingPolicy;
import com.libraryos.circulation.domain.Holiday;
import com.libraryos.circulation.domain.LoanRenewal;
import com.libraryos.circulation.repository.BorrowingPolicyRepository;
import com.libraryos.circulation.repository.HolidayRepository;
import com.libraryos.circulation.repository.LoanRenewalRepository;
import com.libraryos.circulation.service.CirculationService;
import com.libraryos.circulation.service.CirculationService.LoanDto;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class CirculationController {

    private final CirculationService circulationService;
    private final BorrowingPolicyRepository policyRepository;
    private final HolidayRepository holidayRepository;
    private final LoanRenewalRepository renewalRepository;
    private final AuditService auditService;

    public CirculationController(
            CirculationService circulationService,
            BorrowingPolicyRepository policyRepository,
            HolidayRepository holidayRepository,
            LoanRenewalRepository renewalRepository,
            AuditService auditService
    ) {
        this.circulationService = circulationService;
        this.policyRepository = policyRepository;
        this.holidayRepository = holidayRepository;
        this.renewalRepository = renewalRepository;
        this.auditService = auditService;
    }

    public record IssueBookRequest(@NotBlank String copyCode, @NotNull UUID memberId, String notes) {}
    public record ReturnBookRequest(@NotBlank String copyCode, String condition, String notes) {}
    public record RenewRequest(String reason) {}
    public record PolicyUpsertRequest(
            @NotBlank String memberType, @NotBlank String resourceType,
            int maxLoans, int loanDurationDays, int maxRenewals, int renewalDurationDays,
            int gracePeriodDays, BigDecimal dailyFineAmount, BigDecimal maxFineAmount,
            BigDecimal maxUnpaidFineLimit, int reservationPickupHours, boolean allowReferenceBorrow
    ) {}
    public record HolidayRequest(UUID branchId, @NotNull LocalDate holidayDate, @NotBlank String name, boolean isRecurringAnnual) {}

    @PostMapping("/loans/issue")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CIRCULATION_ISSUE')")
    public LoanDto issueBook(@Valid @RequestBody IssueBookRequest req) {
        return circulationService.issueBook(req.copyCode(), req.memberId(), req.notes());
    }

    @PostMapping("/loans/return")
    @PreAuthorize("hasAuthority('CIRCULATION_RETURN')")
    public LoanDto returnBook(@Valid @RequestBody ReturnBookRequest req) {
        return circulationService.returnBook(req.copyCode(), req.condition(), req.notes());
    }

    @PostMapping("/loans/{loanId}/renew")
    @PreAuthorize("hasAuthority('CIRCULATION_RENEW')")
    public LoanDto renewLoan(@PathVariable UUID loanId, @RequestBody(required = false) RenewRequest req) {
        return circulationService.renewLoan(loanId, req != null ? req.reason() : "Requested renewal");
    }

    @GetMapping("/loans/me")
    @PreAuthorize("isAuthenticated()")
    public Page<LoanDto> myLoans(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return circulationService.listMyLoans(PageRequest.of(page, Math.min(size, 100)));
    }

    @GetMapping("/loans")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'LIBRARY_ADMIN', 'SUPER_ADMIN')")
    public Page<LoanDto> listLoans(
            @RequestParam(required = false) List<String> status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        return circulationService.listInstitutionLoans(status, PageRequest.of(page, Math.min(size, 100)));
    }

    @GetMapping("/loans/{loanId}/renewals")
    @PreAuthorize("isAuthenticated()")
    public List<LoanRenewal> renewalHistory(@PathVariable UUID loanId) {
        return renewalRepository.findByLoanIdOrderByRenewedAtDesc(loanId);
    }

    // --- Policies & Holidays ---
    @GetMapping("/policies")
    @PreAuthorize("isAuthenticated()")
    public List<BorrowingPolicy> listPolicies() {
        var actor = SecurityUtils.requirePrincipal();
        return policyRepository.findByInstitutionIdOrderByMemberTypeAscResourceTypeAsc(actor.getInstitutionId());
    }

    @PutMapping("/policies")
    @PreAuthorize("hasAuthority('POLICY_MANAGE')")
    public BorrowingPolicy upsertPolicy(@Valid @RequestBody PolicyUpsertRequest req) {
        var actor = SecurityUtils.requirePrincipal();
        BorrowingPolicy p = policyRepository
                .findByInstitutionIdAndMemberTypeAndResourceType(
                        actor.getInstitutionId(), req.memberType().toUpperCase(), req.resourceType().toUpperCase())
                .orElseGet(() -> {
                    BorrowingPolicy np = new BorrowingPolicy();
                    np.setInstitutionId(actor.getInstitutionId());
                    np.setMemberType(req.memberType().toUpperCase());
                    np.setResourceType(req.resourceType().toUpperCase());
                    return np;
                });
        p.setMaxLoans(req.maxLoans());
        p.setLoanDurationDays(req.loanDurationDays());
        p.setMaxRenewals(req.maxRenewals());
        p.setRenewalDurationDays(req.renewalDurationDays());
        p.setGracePeriodDays(req.gracePeriodDays());
        p.setDailyFineAmount(req.dailyFineAmount());
        p.setMaxFineAmount(req.maxFineAmount());
        p.setMaxUnpaidFineLimit(req.maxUnpaidFineLimit());
        p.setReservationPickupHours(req.reservationPickupHours());
        p.setAllowReferenceBorrow(req.allowReferenceBorrow());
        p.setUpdatedAt(Instant.now());
        BorrowingPolicy saved = policyRepository.save(p);
        auditService.log("BORROWING_POLICY_UPDATED", "POLICY", saved.getId().toString(),
                Map.of("memberType", saved.getMemberType(), "resourceType", saved.getResourceType()));
        return saved;
    }

    @GetMapping("/holidays")
    @PreAuthorize("isAuthenticated()")
    public List<Holiday> listHolidays() {
        var actor = SecurityUtils.requirePrincipal();
        return holidayRepository.findByInstitutionIdOrderByHolidayDateAsc(actor.getInstitutionId());
    }

    @PostMapping("/holidays")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('POLICY_MANAGE')")
    public Holiday createHoliday(@Valid @RequestBody HolidayRequest req) {
        var actor = SecurityUtils.requirePrincipal();
        Holiday h = new Holiday();
        h.setInstitutionId(actor.getInstitutionId());
        h.setBranchId(req.branchId());
        h.setHolidayDate(req.holidayDate());
        h.setName(req.name().trim());
        h.setRecurringAnnual(req.isRecurringAnnual());
        return holidayRepository.save(h);
    }

    @DeleteMapping("/holidays/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('POLICY_MANAGE')")
    public void deleteHoliday(@PathVariable UUID id) {
        holidayRepository.deleteById(id);
    }
}
