package com.libraryos.shared.audit;

import com.libraryos.shared.security.SecurityUtils;
import com.libraryos.shared.security.UserPrincipal;
import org.slf4j.MDC;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

@Service
public class AuditService {

    private final AuditLogRepository repository;

    public AuditService(AuditLogRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void log(String action, String entityType, String entityId, Map<String, Object> details) {
        UserPrincipal actor = SecurityUtils.getCurrentPrincipal().orElse(null);
        AuditLog entry = new AuditLog();
        if (actor != null) {
            entry.setInstitutionId(actor.getInstitutionId());
            entry.setBranchId(actor.getBranchId());
            entry.setActorUserId(actor.getUserId());
            entry.setActorEmail(actor.getEmail());
        }
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setCorrelationId(MDC.get("correlationId"));
        entry.setDetails(details);
        repository.save(entry);
    }

    @Transactional
    public void logWithContext(UUID institutionId, UUID branchId, UUID actorId, String actorEmail,
                               String action, String entityType, String entityId, String ip, Map<String, Object> details) {
        AuditLog entry = new AuditLog();
        entry.setInstitutionId(institutionId);
        entry.setBranchId(branchId);
        entry.setActorUserId(actorId);
        entry.setActorEmail(actorEmail);
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setIpAddress(ip);
        entry.setCorrelationId(MDC.get("correlationId"));
        entry.setDetails(details);
        repository.save(entry);
    }

    @Transactional(readOnly = true)
    public Page<AuditLog> findLogs(UUID institutionId, String actionFilter, Pageable pageable) {
        if (actionFilter != null && !actionFilter.isBlank()) {
            return repository.findByInstitutionIdAndActionContainingIgnoreCaseOrderByCreatedAtDesc(
                    institutionId, actionFilter.trim(), pageable);
        }
        return repository.findByInstitutionIdOrderByCreatedAtDesc(institutionId, pageable);
    }
}
