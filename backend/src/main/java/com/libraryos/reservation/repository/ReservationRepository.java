package com.libraryos.reservation.repository;

import com.libraryos.reservation.domain.Reservation;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReservationRepository extends JpaRepository<Reservation, UUID> {

    boolean existsByTitleIdAndBranchIdAndMemberIdAndStatusIn(UUID titleId, UUID branchId, UUID memberId, List<String> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r FROM Reservation r
            WHERE r.titleId = :titleId AND r.branchId = :branchId AND r.status = 'WAITING'
            ORDER BY r.priorityScore DESC, r.queuedAt ASC
            """)
    List<Reservation> findWaitingQueueForUpdate(@Param("titleId") UUID titleId, @Param("branchId") UUID branchId);

    List<Reservation> findByTitleIdAndBranchIdAndStatusOrderByPriorityScoreDescQueuedAtAsc(UUID titleId, UUID branchId, String status);

    long countByTitleIdAndBranchIdAndStatus(UUID titleId, UUID branchId, String status);

    Page<Reservation> findByMemberIdOrderByQueuedAtDesc(UUID memberId, Pageable pageable);
    Page<Reservation> findByInstitutionIdOrderByQueuedAtDesc(UUID institutionId, Pageable pageable);

    List<Reservation> findByStatusAndExpiresAtBefore(String status, Instant now);
}
