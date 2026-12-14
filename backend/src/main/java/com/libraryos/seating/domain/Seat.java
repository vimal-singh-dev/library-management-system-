package com.libraryos.seating.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "seats")
public class Seat {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID institutionId;

    @Column(nullable = false)
    private UUID branchId;

    @Column(nullable = false)
    private UUID readingRoomId;

    private UUID zoneId;
    private UUID seatTypeId;

    @Column(nullable = false)
    private String seatNumber;

    private String displayLabel;

    @Column(nullable = false)
    private String physicalCondition = "GOOD";

    @Column(name = "is_accessible", nullable = false)
    private boolean isAccessible = false;

    @Column(nullable = false)
    private boolean hasPower = true;

    @Column(nullable = false)
    private boolean hasLocker = false;

    @Column(nullable = false)
    private double xPos = 40;

    @Column(nullable = false)
    private double yPos = 40;

    @Column(nullable = false)
    private double width = 60;

    @Column(nullable = false)
    private double height = 40;

    @Column(nullable = false)
    private double rotation = 0;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @Version
    private Long version;

    public UUID getId() { return id; }
    public UUID getInstitutionId() { return institutionId; }
    public void setInstitutionId(UUID institutionId) { this.institutionId = institutionId; }
    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }
    public UUID getReadingRoomId() { return readingRoomId; }
    public void setReadingRoomId(UUID readingRoomId) { this.readingRoomId = readingRoomId; }
    public UUID getZoneId() { return zoneId; }
    public void setZoneId(UUID zoneId) { this.zoneId = zoneId; }
    public UUID getSeatTypeId() { return seatTypeId; }
    public void setSeatTypeId(UUID seatTypeId) { this.seatTypeId = seatTypeId; }
    public String getSeatNumber() { return seatNumber; }
    public void setSeatNumber(String seatNumber) { this.seatNumber = seatNumber; }
    public String getDisplayLabel() { return displayLabel; }
    public void setDisplayLabel(String displayLabel) { this.displayLabel = displayLabel; }
    public String getPhysicalCondition() { return physicalCondition; }
    public void setPhysicalCondition(String physicalCondition) { this.physicalCondition = physicalCondition; }
    public boolean isAccessible() { return isAccessible; }
    public void setAccessible(boolean accessible) { isAccessible = accessible; }
    public boolean isHasPower() { return hasPower; }
    public void setHasPower(boolean hasPower) { this.hasPower = hasPower; }
    public boolean isHasLocker() { return hasLocker; }
    public void setHasLocker(boolean hasLocker) { this.hasLocker = hasLocker; }
    public double getXPos() { return xPos; }
    public void setXPos(double xPos) { this.xPos = xPos; }
    public double getYPos() { return yPos; }
    public void setYPos(double yPos) { this.yPos = yPos; }
    public double getWidth() { return width; }
    public void setWidth(double width) { this.width = width; }
    public double getHeight() { return height; }
    public void setHeight(double height) { this.height = height; }
    public double getRotation() { return rotation; }
    public void setRotation(double rotation) { this.rotation = rotation; }
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public Long getVersion() { return version; }
}
