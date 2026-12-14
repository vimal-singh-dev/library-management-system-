package com.libraryos.seating.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "membership_plans")
public class MembershipPlan {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "institution_id", nullable = false)
    private UUID institutionId;

    @Column(nullable = false)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(name = "duration_type", nullable = false)
    private String durationType;

    @Column(name = "duration_days", nullable = false)
    private int durationDays = 30;

    @Column(name = "duration_hours")
    private Integer durationHours;

    @Column(name = "seat_mode", nullable = false)
    private String seatMode = "FIXED";

    @Column(name = "shift_id")
    private UUID shiftId;

    @Column(name = "seat_type_id")
    private UUID seatTypeId;

    @Column(name = "base_fee", nullable = false, precision = 12, scale = 2)
    private BigDecimal baseFee;

    @Column(name = "joining_fee", nullable = false, precision = 12, scale = 2)
    private BigDecimal joiningFee = BigDecimal.ZERO;

    @Column(name = "security_deposit", nullable = false, precision = 12, scale = 2)
    private BigDecimal securityDeposit = BigDecimal.ZERO;

    @Column(name = "tax_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal taxPercent = BigDecimal.ZERO;

    @Column(name = "grace_days", nullable = false)
    private int graceDays = 3;

    @Column(name = "includes_locker", nullable = false)
    private boolean includesLocker = false;

    @Column(name = "auto_release_on_overdue", nullable = false)
    private boolean autoReleaseOnOverdue = false;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public UUID getId() { return id; }
    public UUID getInstitutionId() { return institutionId; }
    public void setInstitutionId(UUID institutionId) { this.institutionId = institutionId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDurationType() { return durationType; }
    public void setDurationType(String durationType) { this.durationType = durationType; }
    public int getDurationDays() { return durationDays; }
    public void setDurationDays(int durationDays) { this.durationDays = durationDays; }
    public Integer getDurationHours() { return durationHours; }
    public void setDurationHours(Integer durationHours) { this.durationHours = durationHours; }
    public String getSeatMode() { return seatMode; }
    public void setSeatMode(String seatMode) { this.seatMode = seatMode; }
    public UUID getShiftId() { return shiftId; }
    public void setShiftId(UUID shiftId) { this.shiftId = shiftId; }
    public UUID getSeatTypeId() { return seatTypeId; }
    public void setSeatTypeId(UUID seatTypeId) { this.seatTypeId = seatTypeId; }
    public BigDecimal getBaseFee() { return baseFee; }
    public void setBaseFee(BigDecimal baseFee) { this.baseFee = baseFee; }
    public BigDecimal getJoiningFee() { return joiningFee; }
    public void setJoiningFee(BigDecimal joiningFee) { this.joiningFee = joiningFee; }
    public BigDecimal getSecurityDeposit() { return securityDeposit; }
    public void setSecurityDeposit(BigDecimal securityDeposit) { this.securityDeposit = securityDeposit; }
    public BigDecimal getTaxPercent() { return taxPercent; }
    public void setTaxPercent(BigDecimal taxPercent) { this.taxPercent = taxPercent; }
    public int getGraceDays() { return graceDays; }
    public void setGraceDays(int graceDays) { this.graceDays = graceDays; }
    public boolean isIncludesLocker() { return includesLocker; }
    public void setIncludesLocker(boolean includesLocker) { this.includesLocker = includesLocker; }
    public boolean isAutoReleaseOnOverdue() { return autoReleaseOnOverdue; }
    public void setAutoReleaseOnOverdue(boolean autoReleaseOnOverdue) { this.autoReleaseOnOverdue = autoReleaseOnOverdue; }
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }
    public Instant getCreatedAt() { return createdAt; }
}
