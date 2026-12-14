package com.libraryos.seating.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "seat_transfer_history")
public class SeatTransferHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "institution_id", nullable = false)
    private UUID institutionId;

    @Column(name = "member_id", nullable = false)
    private UUID memberId;

    @Column(name = "seat_membership_id")
    private UUID seatMembershipId;

    @Column(name = "from_seat_id", nullable = false)
    private UUID fromSeatId;

    @Column(name = "to_seat_id", nullable = false)
    private UUID toSeatId;

    @Column(name = "transfer_type", nullable = false)
    private String transferType = "TRANSFER";

    @Column(name = "fee_adjustment", nullable = false, precision = 12, scale = 2)
    private BigDecimal feeAdjustment = BigDecimal.ZERO;

    private String reason;

    @Column(name = "performed_by")
    private UUID performedBy;

    @Column(name = "transferred_at", nullable = false)
    private Instant transferredAt = Instant.now();

    public UUID getId() { return id; }
    public UUID getInstitutionId() { return institutionId; }
    public void setInstitutionId(UUID institutionId) { this.institutionId = institutionId; }
    public UUID getMemberId() { return memberId; }
    public void setMemberId(UUID memberId) { this.memberId = memberId; }
    public UUID getSeatMembershipId() { return seatMembershipId; }
    public void setSeatMembershipId(UUID seatMembershipId) { this.seatMembershipId = seatMembershipId; }
    public UUID getFromSeatId() { return fromSeatId; }
    public void setFromSeatId(UUID fromSeatId) { this.fromSeatId = fromSeatId; }
    public UUID getToSeatId() { return toSeatId; }
    public void setToSeatId(UUID toSeatId) { this.toSeatId = toSeatId; }
    public String getTransferType() { return transferType; }
    public void setTransferType(String transferType) { this.transferType = transferType; }
    public BigDecimal getFeeAdjustment() { return feeAdjustment; }
    public void setFeeAdjustment(BigDecimal feeAdjustment) { this.feeAdjustment = feeAdjustment; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public UUID getPerformedBy() { return performedBy; }
    public void setPerformedBy(UUID performedBy) { this.performedBy = performedBy; }
    public Instant getTransferredAt() { return transferredAt; }
}
