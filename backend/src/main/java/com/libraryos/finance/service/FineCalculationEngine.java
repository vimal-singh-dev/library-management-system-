package com.libraryos.finance.service;

import com.libraryos.circulation.domain.BorrowingPolicy;
import com.libraryos.circulation.domain.Holiday;
import com.libraryos.circulation.service.DueDateCalculator;
import com.libraryos.shared.util.MoneyUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Component
public class FineCalculationEngine {

    private final DueDateCalculator dueDateCalculator;

    public FineCalculationEngine(DueDateCalculator dueDateCalculator) {
        this.dueDateCalculator = dueDateCalculator;
    }

    public record FineAssessment(int billableDays, BigDecimal amount) {}

    /**
     * Computes overdue fine in INR (or configured currency) using BigDecimal, skipping institutional holidays,
     * applying grace period, and enforcing configured maximum fine cap.
     */
    public FineAssessment calculateOverdueFine(
            Instant dueAtUtc,
            Instant returnedAtUtc,
            String timezoneId,
            BorrowingPolicy policy,
            List<Holiday> holidays
    ) {
        if (returnedAtUtc == null || !returnedAtUtc.isAfter(dueAtUtc)) {
            return new FineAssessment(0, MoneyUtils.zero());
        }

        ZoneId zone = ZoneId.of(timezoneId != null ? timezoneId : "Asia/Kolkata");
        LocalDate dueDate = dueAtUtc.atZone(zone).toLocalDate();
        LocalDate returnDate = returnedAtUtc.atZone(zone).toLocalDate();

        if (!returnDate.isAfter(dueDate)) {
            return new FineAssessment(0, MoneyUtils.zero());
        }

        int overdueNonHolidayDays = 0;
        LocalDate cursor = dueDate.plusDays(1);
        while (!cursor.isAfter(returnDate)) {
            if (!dueDateCalculator.isHoliday(cursor, holidays)) {
                overdueNonHolidayDays++;
            }
            cursor = cursor.plusDays(1);
        }

        int billableDays = Math.max(0, overdueNonHolidayDays - policy.getGracePeriodDays());
        if (billableDays == 0 || policy.getDailyFineAmount().compareTo(BigDecimal.ZERO) <= 0) {
            return new FineAssessment(0, MoneyUtils.zero());
        }

        BigDecimal raw = policy.getDailyFineAmount().multiply(BigDecimal.valueOf(billableDays));
        BigDecimal capped = policy.getMaxFineAmount().compareTo(BigDecimal.ZERO) > 0
                ? MoneyUtils.min(raw, policy.getMaxFineAmount())
                : MoneyUtils.scale(raw);

        return new FineAssessment(billableDays, capped);
    }
}
