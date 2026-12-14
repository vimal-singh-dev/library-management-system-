package com.libraryos.circulation.service;

import com.libraryos.circulation.domain.Holiday;
import org.springframework.stereotype.Component;

import java.time.*;
import java.util.List;

@Component
public class DueDateCalculator {

    /**
     * Computes due Instant in UTC by advancing loanDays from issueInstant in the institutional timezone,
     * and rolling forward past weekends (Sunday) or configured holidays so a due date never lands on a closed day.
     */
    public Instant calculateDueDate(Instant startUtc, int durationDays, String timezoneId, List<Holiday> holidays, boolean skipSundays) {
        ZoneId zone = ZoneId.of(timezoneId != null ? timezoneId : "Asia/Kolkata");
        LocalDate candidate = ZonedDateTime.ofInstant(startUtc, zone).toLocalDate().plusDays(durationDays);

        int guard = 0;
        while (guard < 60 && (isHoliday(candidate, holidays) || (skipSundays && candidate.getDayOfWeek() == DayOfWeek.SUNDAY))) {
            candidate = candidate.plusDays(1);
            guard++;
        }

        // End of library business day (23:59:59 in institutional timezone)
        ZonedDateTime endOfDay = candidate.atTime(23, 59, 59).atZone(zone);
        return endOfDay.toInstant();
    }

    public boolean isHoliday(LocalDate date, List<Holiday> holidays) {
        if (holidays == null || holidays.isEmpty()) {
            return false;
        }
        for (Holiday h : holidays) {
            if (h.getHolidayDate().equals(date)) {
                return true;
            }
            if (h.isRecurringAnnual()
                    && h.getHolidayDate().getMonth() == date.getMonth()
                    && h.getHolidayDate().getDayOfMonth() == date.getDayOfMonth()) {
                return true;
            }
        }
        return false;
    }
}
