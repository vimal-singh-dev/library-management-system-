package com.libraryos.finance.service;

import com.libraryos.circulation.domain.BorrowingPolicy;
import com.libraryos.circulation.domain.Holiday;
import com.libraryos.circulation.service.DueDateCalculator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FineCalculationEngineTest {

    private final FineCalculationEngine engine = new FineCalculationEngine(new DueDateCalculator());

    private BorrowingPolicy defaultPolicy() {
        BorrowingPolicy p = new BorrowingPolicy();
        p.setDailyFineAmount(new BigDecimal("5.00"));
        p.setMaxFineAmount(new BigDecimal("50.00"));
        p.setGracePeriodDays(1);
        return p;
    }

    @Test
    void returnsZeroWhenReturnedOnOrBeforeDueDate() {
        Instant due = LocalDate.of(2026, 5, 10).atTime(23, 59).atZone(ZoneId.of("Asia/Kolkata")).toInstant();
        Instant returned = LocalDate.of(2026, 5, 10).atTime(18, 0).atZone(ZoneId.of("Asia/Kolkata")).toInstant();

        var res = engine.calculateOverdueFine(due, returned, "Asia/Kolkata", defaultPolicy(), List.of());
        assertThat(res.billableDays()).isZero();
        assertThat(res.amount()).isEqualByComparingTo("0.00");
    }

    @Test
    void excludesHolidaysAndAppliesGracePeriod() {
        // Due May 10. Returned May 14 = 4 calendar days late. May 11 & May 12 are holidays -> 2 non-holiday days.
        // Minus 1 grace day = 1 billable day * 5.00 = 5.00 INR
        Holiday h1 = new Holiday();
        h1.setHolidayDate(LocalDate.of(2026, 5, 11));
        Holiday h2 = new Holiday();
        h2.setHolidayDate(LocalDate.of(2026, 5, 12));

        Instant due = LocalDate.of(2026, 5, 10).atTime(23, 59).atZone(ZoneId.of("Asia/Kolkata")).toInstant();
        Instant returned = LocalDate.of(2026, 5, 14).atTime(11, 0).atZone(ZoneId.of("Asia/Kolkata")).toInstant();

        var res = engine.calculateOverdueFine(due, returned, "Asia/Kolkata", defaultPolicy(), List.of(h1, h2));
        assertThat(res.billableDays()).isEqualTo(1);
        assertThat(res.amount()).isEqualByComparingTo("5.00");
    }

    @Test
    void capsFineAtConfiguredMaximum() {
        Instant due = LocalDate.of(2026, 1, 1).atTime(23, 59).atZone(ZoneId.of("Asia/Kolkata")).toInstant();
        Instant returned = LocalDate.of(2026, 2, 15).atTime(10, 0).atZone(ZoneId.of("Asia/Kolkata")).toInstant();

        var res = engine.calculateOverdueFine(due, returned, "Asia/Kolkata", defaultPolicy(), List.of());
        assertThat(res.amount()).isEqualByComparingTo("50.00");
    }
}
