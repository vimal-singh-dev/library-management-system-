package com.libraryos.seating.repository;

import com.libraryos.seating.domain.Building;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BuildingRepository extends JpaRepository<Building, UUID> {
    List<Building> findByBranchIdAndIsActiveTrueOrderByNameAsc(UUID branchId);
    List<Building> findByInstitutionIdOrderByNameAsc(UUID institutionId);
    Optional<Building> findByBranchIdAndCode(UUID branchId, String code);
}
