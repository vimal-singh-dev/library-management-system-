package com.libraryos.seating.domain;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "reminder_schedules")
public class ReminderSchedule {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "institution_id", nullable = false)
    private UUID institutionId;

    @Column(name = "offset_days", nullable = false)
    private int offsetDays;

    @Column(nullable = false)
    private String channel = "EMAIL";

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    public UUID getId() { return id; }
    public UUID getInstitutionId() { return institutionId; }
    public void setInstitutionId(UUID institutionId) { this.institutionId = institutionId; }
    public int getOffsetDays() { return offsetDays; }
    public void setOffsetDays(int offsetDays) { this.offsetDays = offsetDays; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }
}
