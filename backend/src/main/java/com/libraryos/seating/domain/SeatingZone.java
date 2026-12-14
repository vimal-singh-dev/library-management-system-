package com.libraryos.seating.domain;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "seating_zones")
public class SeatingZone {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID readingRoomId;

    @Column(nullable = false)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String zoneType = "SILENT";

    @Column(nullable = false)
    private String colorHex = "#3730A3";

    public UUID getId() { return id; }
    public UUID getReadingRoomId() { return readingRoomId; }
    public void setReadingRoomId(UUID readingRoomId) { this.readingRoomId = readingRoomId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getZoneType() { return zoneType; }
    public void setZoneType(String zoneType) { this.zoneType = zoneType; }
    public String getColorHex() { return colorHex; }
    public void setColorHex(String colorHex) { this.colorHex = colorHex; }
}
