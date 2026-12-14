package com.libraryos.seating.repository;

import com.libraryos.seating.domain.SeatBookingOccurrence;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface SeatBookingOccurrenceRepository extends JpaRepository<SeatBookingOccurrence, UUID> {
    List<SeatBookingOccurrence> findByAllocationIdAndStatus(UUID allocationId, String status);
    List<SeatBookingOccurrence> findBySeatIdAndOccurrenceDateAndStatus(UUID seatId, LocalDate date, String status);

    @Query("""
            SELECT o FROM SeatBookingOccurrence o
            WHERE o.seatId = :seatId
              AND o.status = 'BOOKED'
              AND o.startAt < :endAt
              AND o.endAt > :startAt
            """)
    List<SeatBookingOccurrence> findOverlappingOccurrences(@Param("seatId") UUID seatId,
                                                           @Param("startAt") Instant startAt,
                                                           @Param("endAt") Instant endAt);

    @Modifying
    @Query("UPDATE SeatBookingOccurrence o SET o.status = 'CANCELLED' WHERE o.allocationId = :allocationId AND o.status = 'BOOKED'")
    int cancelByAllocationId(@Param("allocationId") UUID allocationId);
}
