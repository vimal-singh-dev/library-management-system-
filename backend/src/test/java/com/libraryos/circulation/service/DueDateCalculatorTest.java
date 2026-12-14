package com.libraryos.circulation.service;

import com.libraryos.circulation.domain.Holiday;
import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DueDateCalculatorTest {

    private final DueDateCalculator calculator = new DueDateCalculator();

    @Test
    void skipsSundayAndInstitutionalHoliday() {
        // 2026-08-14 + 1 day = 2026-08-15 (Independence Day holiday) -> 2026-08-16 (Sunday) -> rolls to Monday 2026-08-17
        Holiday independenceDay = new Holiday();
        independenceDay.setHolidayDate(LocalDate.of(2026, 8, 15));
        independenceDay.setName("Independence Day");
        independenceDay.setRecurringAnnual(true);

        Instant start = LocalDate.of(2026, 8, 14).atTime(10, 0).atZone(ZoneId.of("Asia/Kolkata")).toInstant();
        Instant due = calculator.calculateDueDate(start, 1, "Asia/Kolkata", List.of(independenceDay), true);

        LocalDate dueLocal = due.atZone(ZoneId.of("Asia/Kolkata")).toLocalDate();
        assertThat(dueLocal).isEqualTo(LocalDate.of(2026, 8, 17));
    }

    @Test
    void handlesLeapYearAndMonthEndCorrectly() {
        Instant start = LocalDate.of(2024, 2, 28).atTime(12, 0).atZone(ZoneId.of("Asia/Kolkata")).toInstant();
        Instant due = calculator.calculateDueDate(start, 1, "Asia/Kolkata", List.of(), false);
        assertThat(due.atZone(ZoneId.of("Asia/Kolkata")).toLocalDate()).isEqualTo(LocalDate.of(2024, 2, 29));
    }

    @Test
    void matchesRecurringAnnualHolidayAcrossYears() {
        Holiday republicDay = new Holiday();
        republicDay.setHolidayDate(LocalDate.of(2020, 1, 26));
        republicDay.setName("Republic Day");
        republicDay.setRecurringAnnual(true);

        assertThat(calculator.isHoliday(LocalDate.of(2027, 1, 26), List.of(republicDay))).isTrue();
        assertThat(calculator.isHoliday(LocalDate.of(2027, 1, 27), List.of(republicDay))).isFalse();
    }
}
