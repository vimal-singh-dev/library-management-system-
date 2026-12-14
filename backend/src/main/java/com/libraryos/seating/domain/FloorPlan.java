package com.libraryos.seating.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "floor_plans")
public class FloorPlan {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID institutionId;

    @Column(nullable = false)
    private UUID branchId;

    @Column(nullable = false, unique = true)
    private UUID readingRoomId;

    @Column(nullable = false)
    private String name;

    private UUID activePublishedVersionId;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    public UUID getId() { return id; }
    public UUID getInstitutionId() { return institutionId; }
    public void setInstitutionId(UUID institutionId) { this.institutionId = institutionId; }
    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }
    public UUID getReadingRoomId() { return readingRoomId; }
    public void setReadingRoomId(UUID readingRoomId) { this.readingRoomId = readingRoomId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public UUID getActivePublishedVersionId() { return activePublishedVersionId; }
    public void setActivePublishedVersionId(UUID activePublishedVersionId) { this.activePublishedVersionId = activePublishedVersionId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
