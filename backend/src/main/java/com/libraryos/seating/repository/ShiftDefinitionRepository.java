package com.libraryos.seating.repository;

import com.libraryos.seating.domain.ShiftDefinition;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ShiftDefinitionRepository extends JpaRepository<ShiftDefinition, UUID> {
    List<ShiftDefinition> findByInstitutionIdAndIsActiveTrueOrderByStartTimeAsc(UUID institutionId);
    Optional<ShiftDefinition> findByInstitutionIdAndCode(UUID institutionId, String code);
}
