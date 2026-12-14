package com.libraryos.seating.repository;

import com.libraryos.seating.domain.Seat;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SeatRepository extends JpaRepository<Seat, UUID> {
    List<Seat> findByReadingRoomIdAndIsActiveTrueOrderBySeatNumberAsc(UUID readingRoomId);
    List<Seat> findByBranchIdAndIsActiveTrueOrderBySeatNumberAsc(UUID branchId);
    List<Seat> findByInstitutionIdAndIsActiveTrue(UUID institutionId);
    Optional<Seat> findByReadingRoomIdAndSeatNumber(UUID readingRoomId, String seatNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Seat s WHERE s.id = :id")
    Optional<Seat> findByIdForUpdate(@Param("id") UUID id);

    long countByInstitutionIdAndIsActiveTrue(UUID institutionId);
    long countByBranchIdAndIsActiveTrue(UUID branchId);
    long countByBranchIdAndIsActiveTrueAndPhysicalCondition(UUID branchId, String physicalCondition);
}
