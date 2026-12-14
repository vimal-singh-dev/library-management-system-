package com.libraryos.inventory.repository;

import com.libraryos.inventory.domain.InventoryAudit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface InventoryAuditRepository extends JpaRepository<InventoryAudit, UUID> {
    List<InventoryAudit> findByInstitutionIdOrderByStartedAtDesc(UUID institutionId);
}
