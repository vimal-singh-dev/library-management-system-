package com.libraryos.inventory.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_audit_items")
public class InventoryAuditItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID auditId;

    @Column(nullable = false)
    private UUID copyId;

    @Column(nullable = false)
    private String expectedStatus;

    @Column(nullable = false)
    private boolean found = false;

    private String observedCondition;
    private Instant scannedAt;
    private String notes;

    public UUID getId() { return id; }
    public UUID getAuditId() { return auditId; }
    public void setAuditId(UUID auditId) { this.auditId = auditId; }
    public UUID getCopyId() { return copyId; }
    public void setCopyId(UUID copyId) { this.copyId = copyId; }
    public String getExpectedStatus() { return expectedStatus; }
    public void setExpectedStatus(String expectedStatus) { this.expectedStatus = expectedStatus; }
    public boolean isFound() { return found; }
    public void setFound(boolean found) { this.found = found; }
    public String getObservedCondition() { return observedCondition; }
    public void setObservedCondition(String observedCondition) { this.observedCondition = observedCondition; }
    public Instant getScannedAt() { return scannedAt; }
    public void setScannedAt(Instant scannedAt) { this.scannedAt = scannedAt; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
