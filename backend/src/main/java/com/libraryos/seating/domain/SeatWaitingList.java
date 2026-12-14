package com.libraryos.seating.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "seat_waiting_lists")
public class SeatWaitingList {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "institution_id", nullable = false)
    private UUID institutionId;

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Column(name = "reading_room_id")
    private UUID readingRoomId;

    @Column(name = "preferred_seat_id")
    private UUID preferredSeatId;

    @Column(name = "shift_id")
    private UUID shiftId;

    @Column(name = "member_id", nullable = false)
    private UUID memberId;

    @Column(nullable = false)
    private String status = "WAITING";

    @Column(name = "queued_at", nullable = false)
    private Instant queuedAt = Instant.now();

    public UUID getId() { return id; }
    public UUID getInstitutionId() { return institutionId; }
    public void setInstitutionId(UUID institutionId) { this.institutionId = institutionId; }
    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }
    public UUID getReadingRoomId() { return readingRoomId; }
    public void setReadingRoomId(UUID readingRoomId) { this.readingRoomId = readingRoomId; }
    public UUID getPreferredSeatId() { return preferredSeatId; }
    public void setPreferredSeatId(UUID preferredSeatId) { this.preferredSeatId = preferredSeatId; }
    public UUID getShiftId() { return shiftId; }
    public void setShiftId(UUID shiftId) { this.shiftId = shiftId; }
    public UUID getMemberId() { return memberId; }
    public void setMemberId(UUID memberId) { this.memberId = memberId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getQueuedAt() { return queuedAt; }
}
