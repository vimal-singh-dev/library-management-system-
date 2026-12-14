package com.libraryos.seating.repository;

import com.libraryos.seating.domain.ReminderSchedule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface ReminderScheduleRepository extends JpaRepository<ReminderSchedule, UUID> {
    List<ReminderSchedule> findByInstitutionIdAndIsActiveTrueOrderByOffsetDaysAsc(UUID institutionId);
    List<ReminderSchedule> findByInstitutionIdOrderByOffsetDaysAsc(UUID institutionId);
}
