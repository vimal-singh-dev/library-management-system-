package com.libraryos.seating.repository;

import com.libraryos.seating.domain.BookingHold;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface BookingHoldRepository extends JpaRepository<BookingHold, UUID> {
    Optional<BookingHold> findByReservationId(UUID reservationId);
}
