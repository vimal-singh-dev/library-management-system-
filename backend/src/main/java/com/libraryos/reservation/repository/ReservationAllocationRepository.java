package com.libraryos.reservation.repository;

import com.libraryos.reservation.domain.ReservationAllocation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ReservationAllocationRepository extends JpaRepository<ReservationAllocation, UUID> {
    Optional<ReservationAllocation> findByReservationId(UUID reservationId);
    Optional<ReservationAllocation> findFirstByCopyIdAndReleasedAtIsNull(UUID copyId);
}
