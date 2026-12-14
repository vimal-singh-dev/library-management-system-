package com.libraryos.inventory.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "book_transfers")
public class BookTransfer {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID institutionId;

    @Column(nullable = false)
    private UUID copyId;

    @Column(nullable = false)
    private UUID fromBranchId;

    @Column(nullable = false)
    private UUID toBranchId;

    @Column(nullable = false)
    private String status = "IN_TRANSIT";

    private UUID initiatedBy;
    private UUID receivedBy;
    private String notes;

    @Column(nullable = false)
    private Instant initiatedAt = Instant.now();

    private Instant completedAt;

    public UUID getId() { return id; }
    public UUID getInstitutionId() { return institutionId; }
    public void setInstitutionId(UUID institutionId) { this.institutionId = institutionId; }
    public UUID getCopyId() { return copyId; }
    public void setCopyId(UUID copyId) { this.copyId = copyId; }
    public UUID getFromBranchId() { return fromBranchId; }
    public void setFromBranchId(UUID fromBranchId) { this.fromBranchId = fromBranchId; }
    public UUID getToBranchId() { return toBranchId; }
    public void setToBranchId(UUID toBranchId) { this.toBranchId = toBranchId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public UUID getInitiatedBy() { return initiatedBy; }
    public void setInitiatedBy(UUID initiatedBy) { this.initiatedBy = initiatedBy; }
    public UUID getReceivedBy() { return receivedBy; }
    public void setReceivedBy(UUID receivedBy) { this.receivedBy = receivedBy; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Instant getInitiatedAt() { return initiatedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
}
