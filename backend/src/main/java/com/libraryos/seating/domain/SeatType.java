package com.libraryos.seating.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "seat_types")
public class SeatType {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID institutionId;

    @Column(nullable = false)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal baseMonthlyFee = new BigDecimal("1000.00");

    @Column(name = "is_ac", nullable = false)
    private boolean isAc = true;

    @Column(name = "is_cabin", nullable = false)
    private boolean isCabin = false;

    @Column(nullable = false)
    private boolean hasPowerSocket = true;

    private String description;

    public UUID getId() { return id; }
    public UUID getInstitutionId() { return institutionId; }
    public void setInstitutionId(UUID institutionId) { this.institutionId = institutionId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public BigDecimal getBaseMonthlyFee() { return baseMonthlyFee; }
    public void setBaseMonthlyFee(BigDecimal baseMonthlyFee) { this.baseMonthlyFee = baseMonthlyFee; }
    public boolean isAc() { return isAc; }
    public void setAc(boolean ac) { isAc = ac; }
    public boolean isCabin() { return isCabin; }
    public void setCabin(boolean cabin) { isCabin = cabin; }
    public boolean isHasPowerSocket() { return hasPowerSocket; }
    public void setHasPowerSocket(boolean hasPowerSocket) { this.hasPowerSocket = hasPowerSocket; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
