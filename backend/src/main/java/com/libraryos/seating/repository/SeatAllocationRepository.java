package com.libraryos.seating.repository;

import com.libraryos.seating.domain.SeatAllocation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SeatAllocationRepository extends JpaRepository<SeatAllocation, UUID> {
    List<SeatAllocation> findBySeatIdAndStatus(UUID seatId, String status);
    List<SeatAllocation> findBySeatMembershipIdAndStatus(UUID seatMembershipId, String status);
    List<SeatAllocation> findByBranchIdAndStatus(UUID branchId, String status);
    List<SeatAllocation> findByMemberIdAndStatusOrderByStartAtDesc(UUID memberId, String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM SeatAllocation a WHERE a.id = :id")
    Optional<SeatAllocation> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
            SELECT a FROM SeatAllocation a
            WHERE a.seatId = :seatId
              AND a.status = 'ACTIVE'
              AND a.startAt < :endAt
              AND a.endAt > :startAt
            """)
    List<SeatAllocation> findOverlappingActive(@Param("seatId") UUID seatId,
                                               @Param("startAt") Instant startAt,
                                               @Param("endAt") Instant endAt);
}
