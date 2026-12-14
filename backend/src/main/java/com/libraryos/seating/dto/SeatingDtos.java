package com.libraryos.seating.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class SeatingDtos {

    private SeatingDtos() {}

    public record CreateBuildingRequest(
            @NotNull UUID branchId,
            @NotBlank @Size(max = 32) String code,
            @NotBlank @Size(max = 160) String name,
            String address
    ) {}

    public record CreateFloorRequest(
            @NotNull UUID buildingId,
            int floorNumber,
            @NotBlank @Size(max = 120) String name
    ) {}

    public record CreateRoomRequest(
            @NotNull UUID floorId,
            @NotBlank @Size(max = 32) String code,
            @NotBlank @Size(max = 160) String name,
            String roomType,
            @Min(400) @Max(5000) int widthPx,
            @Min(300) @Max(5000) int heightPx,
            @Min(5) @Max(100) int gridSize
    ) {}

    public record CreateZoneRequest(
            @NotNull UUID readingRoomId,
            @NotBlank @Size(max = 32) String code,
            @NotBlank @Size(max = 120) String name,
            String zoneType,
            String colorHex
    ) {}

    public record CreateSeatTypeRequest(
            @NotBlank @Size(max = 32) String code,
            @NotBlank @Size(max = 120) String name,
            @NotNull @DecimalMin("0.00") BigDecimal baseMonthlyFee,
            boolean isAc,
            boolean isCabin,
            boolean hasPowerSocket,
            String description
    ) {}

    public record CreateSeatRequest(
            @NotNull UUID readingRoomId,
            UUID zoneId,
            UUID seatTypeId,
            @NotBlank @Size(max = 40) String seatNumber,
            String displayLabel,
            boolean isAccessible,
            boolean hasPower,
            boolean hasLocker,
            double xPos,
            double yPos,
            double width,
            double height,
            double rotation
    ) {}

    public record BulkGenerateSeatsRequest(
            @NotNull UUID readingRoomId,
            UUID zoneId,
            UUID seatTypeId,
            @NotBlank String prefix,
            int startNumber,
            @Min(1) @Max(20) int rows,
            @Min(1) @Max(25) int columns,
            double startX,
            double startY,
            double seatWidth,
            double seatHeight,
            double gapX,
            double gapY,
            boolean hasPower,
            boolean isAccessible
    ) {}

    public record FloorPlanSaveDraftRequest(
            int canvasWidth,
            int canvasHeight,
            int gridSize,
            @NotNull List<Map<String, Object>> objects,
            String notes
    ) {}

    public record CreateShiftRequest(
            UUID branchId,
            @NotBlank @Size(max = 32) String code,
            @NotBlank @Size(max = 120) String name,
            @NotNull LocalTime startTime,
            @NotNull LocalTime endTime,
            boolean crossesMidnight,
            boolean isFullDay
    ) {}

    public record CreateMembershipPlanRequest(
            @NotBlank @Size(max = 32) String code,
            @NotBlank @Size(max = 160) String name,
            @NotBlank String durationType,
            @Min(1) int durationDays,
            Integer durationHours,
            @NotBlank String seatMode,
            UUID shiftId,
            UUID seatTypeId,
            @NotNull @DecimalMin("0.00") BigDecimal baseFee,
            @NotNull @DecimalMin("0.00") BigDecimal joiningFee,
            @NotNull @DecimalMin("0.00") BigDecimal securityDeposit,
            @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal taxPercent,
            @Min(0) int graceDays,
            boolean includesLocker,
            boolean autoReleaseOnOverdue
    ) {}

    public record AssignSeatRequest(
            @NotNull UUID memberId,
            UUID seatMembershipId,
            UUID shiftId,
            @NotBlank String allocationType,
            @NotNull Instant startAt,
            @NotNull Instant endAt
    ) {}

    public record RegisterAndAssignMemberRequest(
            @NotNull UUID branchId,
            @NotBlank @Size(max = 160) String fullName,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, max = 20) String phone,
            String memberType,
            String address,
            String occupationOrCourse,
            String emergencyContact,
            @NotNull UUID planId,
            UUID seatId,
            UUID shiftId,
            String promoCode,
            String lockerNumber,
            Instant startAt,
            @DecimalMin("0.00") BigDecimal initialPaymentAmount,
            String paymentMethod,
            String idempotencyKey,
            String notes
    ) {}

    public record TransferSeatRequest(
            @NotNull UUID seatMembershipId,
            @NotNull UUID toSeatId,
            @DecimalMin("-100000.00") BigDecimal feeAdjustment,
            String reason
    ) {}

    public record SwapSeatsRequest(
            @NotNull UUID firstMembershipId,
            @NotNull UUID secondMembershipId,
            String reason
    ) {}

    public record RenewMembershipRequest(
            @Min(1) int cycles,
            String promoCode,
            @DecimalMin("0.00") BigDecimal paidAmount,
            String paymentMethod,
            String idempotencyKey
    ) {}

    public record FreezeActionRequest(
            @NotBlank String action,
            int extendDays,
            String reason
    ) {}

    public record CollectPaymentRequest(
            @NotNull UUID invoiceId,
            @NotNull @DecimalMin("0.01") BigDecimal amount,
            @NotBlank String method,
            @NotBlank String idempotencyKey,
            String notes
    ) {}

    public record CreateReservationRequest(
            @NotNull UUID branchId,
            @NotNull UUID seatId,
            UUID memberId,
            UUID shiftId,
            @NotNull Instant desiredStartAt,
            @NotNull Instant desiredEndAt,
            boolean holdOnly,
            String notes
    ) {}

    public record CheckInRequest(
            UUID branchId,
            String qrToken,
            String cardNumber,
            UUID memberId,
            UUID seatId,
            String method,
            boolean visitor,
            String visitorName,
            String notes
    ) {}

    public record CheckOutRequest(
            UUID sessionId,
            UUID memberId,
            String qrToken
    ) {}

    public record AttendanceCorrectionRequest(
            @NotNull Instant newCheckInAt,
            Instant newCheckOutAt,
            @NotBlank String reason
    ) {}

    public record MaintenanceRequest(
            @NotBlank String issueType,
            String description,
            boolean resolve
    ) {}

    public record SendRemindersRequest(
            List<UUID> invoiceIds,
            @NotBlank String channel
    ) {}

    public record LiveSeatView(
            UUID seatId,
            String seatNumber,
            String displayLabel,
            UUID readingRoomId,
            UUID zoneId,
            String zoneName,
            String zoneColor,
            UUID seatTypeId,
            String seatTypeName,
            double xPos,
            double yPos,
            double width,
            double height,
            double rotation,
            boolean isAccessible,
            boolean hasPower,
            boolean hasLocker,
            String physicalCondition,
            String bookingAvailability,
            String membershipStatus,
            String attendanceStatus,
            String paymentStatus,
            String reservationStatus,
            String visualStatus,
            UUID currentMembershipId,
            UUID assignedMemberId,
            String memberCode,
            String memberName,
            String memberPhone,
            String memberEmail,
            String planName,
            String shiftName,
            Instant membershipStartAt,
            Instant membershipEndAt,
            BigDecimal outstandingBalance,
            Instant nextDueAt,
            Instant lastCheckInAt
    ) {}
}
