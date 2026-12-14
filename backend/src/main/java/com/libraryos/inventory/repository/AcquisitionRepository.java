package com.libraryos.inventory.repository;

import com.libraryos.inventory.domain.Acquisition;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AcquisitionRepository extends JpaRepository<Acquisition, UUID> {
    List<Acquisition> findByInstitutionIdOrderByAcquiredAtDesc(UUID institutionId);
}
