package com.libraryos.seating.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "floor_plan_objects")
public class FloorPlanObject {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "floor_plan_version_id", nullable = false)
    private UUID floorPlanVersionId;

    @Column(name = "object_key", nullable = false)
    private String objectKey;

    @Column(name = "object_type", nullable = false)
    private String objectType;

    @Column(name = "seat_id")
    private UUID seatId;

    @Column(name = "zone_id")
    private UUID zoneId;

    private String label;

    @Column(name = "x_pos", nullable = false)
    private double xPos;

    @Column(name = "y_pos", nullable = false)
    private double yPos;

    @Column(nullable = false)
    private double width;

    @Column(nullable = false)
    private double height;

    @Column(nullable = false)
    private double rotation = 0;

    @Column(nullable = false)
    private boolean visible = true;

    @Column(name = "z_index", nullable = false)
    private int zIndex = 1;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "properties", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> properties = Map.of();

    public UUID getId() { return id; }
    public UUID getFloorPlanVersionId() { return floorPlanVersionId; }
    public void setFloorPlanVersionId(UUID floorPlanVersionId) { this.floorPlanVersionId = floorPlanVersionId; }
    public String getObjectKey() { return objectKey; }
    public void setObjectKey(String objectKey) { this.objectKey = objectKey; }
    public String getObjectType() { return objectType; }
    public void setObjectType(String objectType) { this.objectType = objectType; }
    public UUID getSeatId() { return seatId; }
    public void setSeatId(UUID seatId) { this.seatId = seatId; }
    public UUID getZoneId() { return zoneId; }
    public void setZoneId(UUID zoneId) { this.zoneId = zoneId; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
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
    public boolean isVisible() { return visible; }
    public void setVisible(boolean visible) { this.visible = visible; }
    public int getZIndex() { return zIndex; }
    public void setZIndex(int zIndex) { this.zIndex = zIndex; }
    public Map<String, Object> getProperties() { return properties; }
    public void setProperties(Map<String, Object> properties) { this.properties = properties == null ? Map.of() : properties; }
}
