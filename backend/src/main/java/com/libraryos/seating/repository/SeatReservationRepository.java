package com.libraryos.seating.repository;

import com.libraryos.seating.domain.SeatReservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface SeatReservationRepository extends JpaRepository<SeatReservation, UUID> {
    List<SeatReservation> findByBranchIdOrderByCreatedAtDesc(UUID branchId);
    List<SeatReservation> findByMemberIdOrderByCreatedAtDesc(UUID memberId);
    List<SeatReservation> findBySeatIdAndStatusIn(UUID seatId, Collection<String> statuses);

    @Query("""
            SELECT r FROM SeatReservation r
            WHERE r.seatId = :seatId
              AND r.status IN ('HOLD', 'CONFIRMED')
              AND r.desiredStartAt < :endAt
              AND r.desiredEndAt > :startAt
            """)
    List<SeatReservation> findConflictingReservations(@Param("seatId") UUID seatId,
                                                      @Param("startAt") Instant startAt,
                                                      @Param("endAt") Instant endAt);

    @Query("SELECT r FROM SeatReservation r WHERE r.status = 'HOLD' AND r.holdExpiresAt <= :now")
    List<SeatReservation> findExpiredHolds(@Param("now") Instant now);
}
