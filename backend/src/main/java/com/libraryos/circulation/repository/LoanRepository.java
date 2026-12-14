package com.libraryos.circulation.repository;

import com.libraryos.circulation.domain.Loan;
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

public interface LoanRepository extends JpaRepository<Loan, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM Loan l WHERE l.id = :id")
    Optional<Loan> findByIdForUpdate(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM Loan l WHERE l.copyId = :copyId AND l.status IN ('ACTIVE', 'OVERDUE')")
    Optional<Loan> findActiveByCopyIdForUpdate(@Param("copyId") UUID copyId);

    long countByMemberIdAndStatusIn(UUID memberId, List<String> statuses);
    Page<Loan> findByMemberIdOrderByIssuedAtDesc(UUID memberId, Pageable pageable);
    Page<Loan> findByInstitutionIdAndStatusInOrderByDueAtAsc(UUID institutionId, List<String> statuses, Pageable pageable);
    List<Loan> findByStatusAndDueAtBefore(String status, Instant threshold);
    List<Loan> findByStatusAndDueAtBetween(String status, Instant start, Instant end);

    long countByInstitutionIdAndStatusIn(UUID institutionId, List<String> statuses);
}
