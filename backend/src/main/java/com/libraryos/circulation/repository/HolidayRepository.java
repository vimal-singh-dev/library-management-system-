package com.libraryos.circulation.repository;

import com.libraryos.circulation.domain.Holiday;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface HolidayRepository extends JpaRepository<Holiday, UUID> {
    @Query("SELECT h FROM Holiday h WHERE h.institutionId = :instId AND (h.branchId IS NULL OR h.branchId = :branchId) ORDER BY h.holidayDate ASC")
    List<Holiday> findApplicableHolidays(@Param("instId") UUID institutionId, @Param("branchId") UUID branchId);

    List<Holiday> findByInstitutionIdOrderByHolidayDateAsc(UUID institutionId);
}
