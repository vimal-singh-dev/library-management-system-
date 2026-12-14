package com.libraryos.seating.repository;

import com.libraryos.seating.domain.SeatMembership;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SeatMembershipRepository extends JpaRepository<SeatMembership, UUID> {
    List<SeatMembership> findByBranchIdAndStatusInOrderByEndAtAsc(UUID branchId, Collection<String> statuses);
    List<SeatMembership> findByMemberIdOrderByCreatedAtDesc(UUID memberId);
    List<SeatMembership> findBySeatIdAndStatusIn(UUID seatId, Collection<String> statuses);
    List<SeatMembership> findByInstitutionIdOrderByCreatedAtDesc(UUID institutionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM SeatMembership m WHERE m.id = :id")
    Optional<SeatMembership> findByIdForUpdate(@Param("id") UUID id);

    @Query("SELECT m FROM SeatMembership m WHERE m.status IN ('ACTIVE','EXPIRING_SOON') AND m.endAt <= :now")
    List<SeatMembership> findExpiredCandidates(@Param("now") Instant now);

    @Query("SELECT m FROM SeatMembership m WHERE m.status = 'ACTIVE' AND m.endAt > :now AND m.endAt <= :soonThreshold")
    List<SeatMembership> findExpiringSoonCandidates(@Param("now") Instant now, @Param("soonThreshold") Instant soonThreshold);

    long countByBranchIdAndStatusIn(UUID branchId, Collection<String> statuses);
}
