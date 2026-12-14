package com.libraryos.circulation.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "borrowing_policies")
public class BorrowingPolicy {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID institutionId;

    @Column(nullable = false)
    private String memberType;

    @Column(nullable = false)
    private String resourceType = "BOOK";

    @Column(nullable = false)
    private int maxLoans = 5;

    @Column(nullable = false)
    private int loanDurationDays = 14;

    @Column(nullable = false)
    private int maxRenewals = 2;

    @Column(nullable = false)
    private int renewalDurationDays = 7;

    @Column(nullable = false)
    private int gracePeriodDays = 0;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal dailyFineAmount = new BigDecimal("5.00");

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal maxFineAmount = new BigDecimal("500.00");

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal maxUnpaidFineLimit = new BigDecimal("200.00");

    @Column(nullable = false)
    private int reservationPickupHours = 48;

    @Column(nullable = false)
    private boolean allowReferenceBorrow = false;

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    public UUID getId() { return id; }
    public UUID getInstitutionId() { return institutionId; }
    public void setInstitutionId(UUID institutionId) { this.institutionId = institutionId; }
    public String getMemberType() { return memberType; }
    public void setMemberType(String memberType) { this.memberType = memberType; }
    public String getResourceType() { return resourceType; }
    public void setResourceType(String resourceType) { this.resourceType = resourceType; }
    public int getMaxLoans() { return maxLoans; }
    public void setMaxLoans(int maxLoans) { this.maxLoans = maxLoans; }
    public int getLoanDurationDays() { return loanDurationDays; }
    public void setLoanDurationDays(int loanDurationDays) { this.loanDurationDays = loanDurationDays; }
    public int getMaxRenewals() { return maxRenewals; }
    public void setMaxRenewals(int maxRenewals) { this.maxRenewals = maxRenewals; }
    public int getRenewalDurationDays() { return renewalDurationDays; }
    public void setRenewalDurationDays(int renewalDurationDays) { this.renewalDurationDays = renewalDurationDays; }
    public int getGracePeriodDays() { return gracePeriodDays; }
    public void setGracePeriodDays(int gracePeriodDays) { this.gracePeriodDays = gracePeriodDays; }
    public BigDecimal getDailyFineAmount() { return dailyFineAmount; }
    public void setDailyFineAmount(BigDecimal dailyFineAmount) { this.dailyFineAmount = dailyFineAmount; }
    public BigDecimal getMaxFineAmount() { return maxFineAmount; }
    public void setMaxFineAmount(BigDecimal maxFineAmount) { this.maxFineAmount = maxFineAmount; }
    public BigDecimal getMaxUnpaidFineLimit() { return maxUnpaidFineLimit; }
    public void setMaxUnpaidFineLimit(BigDecimal maxUnpaidFineLimit) { this.maxUnpaidFineLimit = maxUnpaidFineLimit; }
    public int getReservationPickupHours() { return reservationPickupHours; }
    public void setReservationPickupHours(int reservationPickupHours) { this.reservationPickupHours = reservationPickupHours; }
    public boolean isAllowReferenceBorrow() { return allowReferenceBorrow; }
    public void setAllowReferenceBorrow(boolean allowReferenceBorrow) { this.allowReferenceBorrow = allowReferenceBorrow; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
