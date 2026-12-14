package com.libraryos.circulation.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "loan_renewals")
public class LoanRenewal {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID loanId;

    @Column(nullable = false)
    private UUID renewedBy;

    @Column(nullable = false)
    private Instant previousDueAt;

    @Column(nullable = false)
    private Instant newDueAt;

    private String reason;

    @Column(nullable = false)
    private Instant renewedAt = Instant.now();

    public UUID getId() { return id; }
    public UUID getLoanId() { return loanId; }
    public void setLoanId(UUID loanId) { this.loanId = loanId; }
    public UUID getRenewedBy() { return renewedBy; }
    public void setRenewedBy(UUID renewedBy) { this.renewedBy = renewedBy; }
    public Instant getPreviousDueAt() { return previousDueAt; }
    public void setPreviousDueAt(Instant previousDueAt) { this.previousDueAt = previousDueAt; }
    public Instant getNewDueAt() { return newDueAt; }
    public void setNewDueAt(Instant newDueAt) { this.newDueAt = newDueAt; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Instant getRenewedAt() { return renewedAt; }
}
