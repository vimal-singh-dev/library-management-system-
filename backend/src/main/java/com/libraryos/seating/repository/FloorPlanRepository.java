package com.libraryos.seating.repository;

import com.libraryos.seating.domain.FloorPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FloorPlanRepository extends JpaRepository<FloorPlan, UUID> {
    Optional<FloorPlan> findByReadingRoomId(UUID readingRoomId);
    List<FloorPlan> findByBranchIdOrderByNameAsc(UUID branchId);
    List<FloorPlan> findByInstitutionIdOrderByNameAsc(UUID institutionId);
}
