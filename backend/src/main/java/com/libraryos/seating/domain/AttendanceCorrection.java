package com.libraryos.seating.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "attendance_corrections")
public class AttendanceCorrection {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "attendance_session_id", nullable = false)
    private UUID attendanceSessionId;

    @Column(name = "corrected_by", nullable = false)
    private UUID correctedBy;

    @Column(name = "previous_check_in", nullable = false)
    private Instant previousCheckIn;

    @Column(name = "previous_check_out")
    private Instant previousCheckOut;

    @Column(name = "new_check_in", nullable = false)
    private Instant newCheckIn;

    @Column(name = "new_check_out")
    private Instant newCheckOut;

    @Column(nullable = false)
    private String reason;

    @Column(name = "corrected_at", nullable = false)
    private Instant correctedAt = Instant.now();

    public UUID getId() { return id; }
    public UUID getAttendanceSessionId() { return attendanceSessionId; }
    public void setAttendanceSessionId(UUID attendanceSessionId) { this.attendanceSessionId = attendanceSessionId; }
    public UUID getCorrectedBy() { return correctedBy; }
    public void setCorrectedBy(UUID correctedBy) { this.correctedBy = correctedBy; }
    public Instant getPreviousCheckIn() { return previousCheckIn; }
    public void setPreviousCheckIn(Instant previousCheckIn) { this.previousCheckIn = previousCheckIn; }
    public Instant getPreviousCheckOut() { return previousCheckOut; }
    public void setPreviousCheckOut(Instant previousCheckOut) { this.previousCheckOut = previousCheckOut; }
    public Instant getNewCheckIn() { return newCheckIn; }
    public void setNewCheckIn(Instant newCheckIn) { this.newCheckIn = newCheckIn; }
    public Instant getNewCheckOut() { return newCheckOut; }
    public void setNewCheckOut(Instant newCheckOut) { this.newCheckOut = newCheckOut; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Instant getCorrectedAt() { return correctedAt; }
}
