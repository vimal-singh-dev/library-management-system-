package com.libraryos.inventory.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_audits")
public class InventoryAudit {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID institutionId;

    @Column(nullable = false)
    private UUID branchId;

    @Column(nullable = false)
    private String auditName;

    @Column(nullable = false)
    private String status = "IN_PROGRESS";

    private UUID startedBy;
    private UUID completedBy;

    @Column(nullable = false)
    private Instant startedAt = Instant.now();

    private Instant completedAt;
    private int totalExpected = 0;
    private int totalVerified = 0;
    private int totalMissing = 0;

    public UUID getId() { return id; }
    public UUID getInstitutionId() { return institutionId; }
    public void setInstitutionId(UUID institutionId) { this.institutionId = institutionId; }
    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }
    public String getAuditName() { return auditName; }
    public void setAuditName(String auditName) { this.auditName = auditName; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public UUID getStartedBy() { return startedBy; }
    public void setStartedBy(UUID startedBy) { this.startedBy = startedBy; }
    public UUID getCompletedBy() { return completedBy; }
    public void setCompletedBy(UUID completedBy) { this.completedBy = completedBy; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
    public int getTotalExpected() { return totalExpected; }
    public void setTotalExpected(int totalExpected) { this.totalExpected = totalExpected; }
    public int getTotalVerified() { return totalVerified; }
    public void setTotalVerified(int totalVerified) { this.totalVerified = totalVerified; }
    public int getTotalMissing() { return totalMissing; }
    public void setTotalMissing(int totalMissing) { this.totalMissing = totalMissing; }
}
