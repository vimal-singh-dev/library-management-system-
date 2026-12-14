package com.libraryos.seating.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "membership_freeze_history")
public class MembershipFreezeHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "seat_membership_id", nullable = false)
    private UUID seatMembershipId;

    @Column(nullable = false)
    private String action;

    private String reason;

    @Column(name = "days_extended", nullable = false)
    private int daysExtended = 0;

    @Column(name = "performed_by")
    private UUID performedBy;

    @Column(name = "performed_at", nullable = false)
    private Instant performedAt = Instant.now();

    public UUID getId() { return id; }
    public UUID getSeatMembershipId() { return seatMembershipId; }
    public void setSeatMembershipId(UUID seatMembershipId) { this.seatMembershipId = seatMembershipId; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public int getDaysExtended() { return daysExtended; }
    public void setDaysExtended(int daysExtended) { this.daysExtended = daysExtended; }
    public UUID getPerformedBy() { return performedBy; }
    public void setPerformedBy(UUID performedBy) { this.performedBy = performedBy; }
    public Instant getPerformedAt() { return performedAt; }
}
