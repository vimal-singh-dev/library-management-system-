package com.libraryos.inventory.repository;

import com.libraryos.inventory.domain.InventoryAuditItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InventoryAuditItemRepository extends JpaRepository<InventoryAuditItem, UUID> {
    List<InventoryAuditItem> findByAuditId(UUID auditId);
    Optional<InventoryAuditItem> findByAuditIdAndCopyId(UUID auditId, UUID copyId);
}
