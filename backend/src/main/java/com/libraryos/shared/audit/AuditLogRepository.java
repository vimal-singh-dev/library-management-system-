package com.libraryos.shared.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {
    Page<AuditLog> findByInstitutionIdOrderByCreatedAtDesc(UUID institutionId, Pageable pageable);
    Page<AuditLog> findByInstitutionIdAndActionContainingIgnoreCaseOrderByCreatedAtDesc(
            UUID institutionId, String action, Pageable pageable);
}
