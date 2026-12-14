package com.libraryos.seating.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "seat_reservations")
public class SeatReservation {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "institution_id", nullable = false)
    private UUID institutionId;

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Column(name = "seat_id", nullable = false)
    private UUID seatId;

    @Column(name = "member_id", nullable = false)
    private UUID memberId;

    @Column(name = "shift_id")
    private UUID shiftId;

    @Column(name = "desired_start_at", nullable = false)
    private Instant desiredStartAt;

    @Column(name = "desired_end_at", nullable = false)
    private Instant desiredEndAt;

    @Column(name = "hold_expires_at")
    private Instant holdExpiresAt;

    @Column(nullable = false)
    private String status = "CONFIRMED";

    @Column(name = "priority_score", nullable = false)
    private int priorityScore = 0;

    private String notes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Version
    private Long version;

    public UUID getId() { return id; }
    public UUID getInstitutionId() { return institutionId; }
    public void setInstitutionId(UUID institutionId) { this.institutionId = institutionId; }
    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }
    public UUID getSeatId() { return seatId; }
    public void setSeatId(UUID seatId) { this.seatId = seatId; }
    public UUID getMemberId() { return memberId; }
    public void setMemberId(UUID memberId) { this.memberId = memberId; }
    public UUID getShiftId() { return shiftId; }
    public void setShiftId(UUID shiftId) { this.shiftId = shiftId; }
    public Instant getDesiredStartAt() { return desiredStartAt; }
    public void setDesiredStartAt(Instant desiredStartAt) { this.desiredStartAt = desiredStartAt; }
    public Instant getDesiredEndAt() { return desiredEndAt; }
    public void setDesiredEndAt(Instant desiredEndAt) { this.desiredEndAt = desiredEndAt; }
    public Instant getHoldExpiresAt() { return holdExpiresAt; }
    public void setHoldExpiresAt(Instant holdExpiresAt) { this.holdExpiresAt = holdExpiresAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getPriorityScore() { return priorityScore; }
    public void setPriorityScore(int priorityScore) { this.priorityScore = priorityScore; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Instant getCreatedAt() { return createdAt; }
    public Long getVersion() { return version; }
}
