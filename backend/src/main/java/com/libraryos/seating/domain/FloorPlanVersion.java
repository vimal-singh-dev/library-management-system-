package com.libraryos.seating.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "floor_plan_versions")
public class FloorPlanVersion {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID floorPlanId;

    @Column(nullable = false)
    private int versionNumber;

    @Column(nullable = false)
    private String status = "DRAFT";

    @Column(nullable = false)
    private int canvasWidth = 1200;

    @Column(nullable = false)
    private int canvasHeight = 800;

    @Column(nullable = false)
    private int gridSize = 20;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "layout_json", columnDefinition = "jsonb", nullable = false)
    private List<Map<String, Object>> layoutJson = List.of();

    private String notes;
    private UUID createdBy;
    private UUID publishedBy;
    private Instant publishedAt;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Version
    private Long version;

    public UUID getId() { return id; }
    public UUID getFloorPlanId() { return floorPlanId; }
    public void setFloorPlanId(UUID floorPlanId) { this.floorPlanId = floorPlanId; }
    public int getVersionNumber() { return versionNumber; }
    public void setVersionNumber(int versionNumber) { this.versionNumber = versionNumber; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getCanvasWidth() { return canvasWidth; }
    public void setCanvasWidth(int canvasWidth) { this.canvasWidth = canvasWidth; }
    public int getCanvasHeight() { return canvasHeight; }
    public void setCanvasHeight(int canvasHeight) { this.canvasHeight = canvasHeight; }
    public int getGridSize() { return gridSize; }
    public void setGridSize(int gridSize) { this.gridSize = gridSize; }
    public List<Map<String, Object>> getLayoutJson() { return layoutJson; }
    public void setLayoutJson(List<Map<String, Object>> layoutJson) { this.layoutJson = layoutJson == null ? List.of() : layoutJson; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public UUID getPublishedBy() { return publishedBy; }
    public void setPublishedBy(UUID publishedBy) { this.publishedBy = publishedBy; }
    public Instant getPublishedAt() { return publishedAt; }
    public void setPublishedAt(Instant publishedAt) { this.publishedAt = publishedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Long getVersion() { return version; }
}
