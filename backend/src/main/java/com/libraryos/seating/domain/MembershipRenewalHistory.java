package com.libraryos.seating.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "membership_renewal_history")
public class MembershipRenewalHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "seat_membership_id", nullable = false)
    private UUID seatMembershipId;

    @Column(name = "previous_end_at", nullable = false)
    private Instant previousEndAt;

    @Column(name = "new_end_at", nullable = false)
    private Instant newEndAt;

    @Column(name = "renewal_fee", nullable = false, precision = 12, scale = 2)
    private BigDecimal renewalFee;

    @Column(name = "renewed_by")
    private UUID renewedBy;

    @Column(name = "renewed_at", nullable = false)
    private Instant renewedAt = Instant.now();

    public UUID getId() { return id; }
    public UUID getSeatMembershipId() { return seatMembershipId; }
    public void setSeatMembershipId(UUID seatMembershipId) { this.seatMembershipId = seatMembershipId; }
    public Instant getPreviousEndAt() { return previousEndAt; }
    public void setPreviousEndAt(Instant previousEndAt) { this.previousEndAt = previousEndAt; }
    public Instant getNewEndAt() { return newEndAt; }
    public void setNewEndAt(Instant newEndAt) { this.newEndAt = newEndAt; }
    public BigDecimal getRenewalFee() { return renewalFee; }
    public void setRenewalFee(BigDecimal renewalFee) { this.renewalFee = renewalFee; }
    public UUID getRenewedBy() { return renewedBy; }
    public void setRenewedBy(UUID renewedBy) { this.renewedBy = renewedBy; }
    public Instant getRenewedAt() { return renewedAt; }
}
