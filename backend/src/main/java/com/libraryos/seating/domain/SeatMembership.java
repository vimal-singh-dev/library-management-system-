package com.libraryos.seating.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "seat_memberships")
public class SeatMembership {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "institution_id", nullable = false)
    private UUID institutionId;

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Column(name = "member_id", nullable = false)
    private UUID memberId;

    @Column(name = "plan_id", nullable = false)
    private UUID planId;

    @Column(name = "seat_id")
    private UUID seatId;

    @Column(name = "shift_id")
    private UUID shiftId;

    @Column(name = "locker_number")
    private String lockerNumber;

    @Column(nullable = false)
    private String status = "ACTIVE";

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Column(name = "grace_until")
    private Instant graceUntil;

    @Column(name = "frozen_at")
    private Instant frozenAt;

    @Column(name = "auto_renew", nullable = false)
    private boolean autoRenew = false;

    @Column(name = "agreed_base_fee", nullable = false, precision = 12, scale = 2)
    private BigDecimal agreedBaseFee;

    @Column(name = "agreed_joining_fee", nullable = false, precision = 12, scale = 2)
    private BigDecimal agreedJoiningFee = BigDecimal.ZERO;

    @Column(name = "agreed_deposit", nullable = false, precision = 12, scale = 2)
    private BigDecimal agreedDeposit = BigDecimal.ZERO;

    @Column(name = "agreed_discount", nullable = false, precision = 12, scale = 2)
    private BigDecimal agreedDiscount = BigDecimal.ZERO;

    @Column(name = "agreed_tax", nullable = false, precision = 12, scale = 2)
    private BigDecimal agreedTax = BigDecimal.ZERO;

    @Column(name = "agreed_total_fee", nullable = false, precision = 12, scale = 2)
    private BigDecimal agreedTotalFee;

    private String notes;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @Version
    private Long version;

    public UUID getId() { return id; }
    public UUID getInstitutionId() { return institutionId; }
    public void setInstitutionId(UUID institutionId) { this.institutionId = institutionId; }
    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }
    public UUID getMemberId() { return memberId; }
    public void setMemberId(UUID memberId) { this.memberId = memberId; }
    public UUID getPlanId() { return planId; }
    public void setPlanId(UUID planId) { this.planId = planId; }
    public UUID getSeatId() { return seatId; }
    public void setSeatId(UUID seatId) { this.seatId = seatId; }
    public UUID getShiftId() { return shiftId; }
    public void setShiftId(UUID shiftId) { this.shiftId = shiftId; }
    public String getLockerNumber() { return lockerNumber; }
    public void setLockerNumber(String lockerNumber) { this.lockerNumber = lockerNumber; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getStartAt() { return startAt; }
    public void setStartAt(Instant startAt) { this.startAt = startAt; }
    public Instant getEndAt() { return endAt; }
    public void setEndAt(Instant endAt) { this.endAt = endAt; }
    public Instant getGraceUntil() { return graceUntil; }
    public void setGraceUntil(Instant graceUntil) { this.graceUntil = graceUntil; }
    public Instant getFrozenAt() { return frozenAt; }
    public void setFrozenAt(Instant frozenAt) { this.frozenAt = frozenAt; }
    public boolean isAutoRenew() { return autoRenew; }
    public void setAutoRenew(boolean autoRenew) { this.autoRenew = autoRenew; }
    public BigDecimal getAgreedBaseFee() { return agreedBaseFee; }
    public void setAgreedBaseFee(BigDecimal agreedBaseFee) { this.agreedBaseFee = agreedBaseFee; }
    public BigDecimal getAgreedJoiningFee() { return agreedJoiningFee; }
    public void setAgreedJoiningFee(BigDecimal agreedJoiningFee) { this.agreedJoiningFee = agreedJoiningFee; }
    public BigDecimal getAgreedDeposit() { return agreedDeposit; }
    public void setAgreedDeposit(BigDecimal agreedDeposit) { this.agreedDeposit = agreedDeposit; }
    public BigDecimal getAgreedDiscount() { return agreedDiscount; }
    public void setAgreedDiscount(BigDecimal agreedDiscount) { this.agreedDiscount = agreedDiscount; }
    public BigDecimal getAgreedTax() { return agreedTax; }
    public void setAgreedTax(BigDecimal agreedTax) { this.agreedTax = agreedTax; }
    public BigDecimal getAgreedTotalFee() { return agreedTotalFee; }
    public void setAgreedTotalFee(BigDecimal agreedTotalFee) { this.agreedTotalFee = agreedTotalFee; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public Long getVersion() { return version; }
}
