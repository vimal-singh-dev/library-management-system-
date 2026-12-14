package com.libraryos.inventory.repository;

import com.libraryos.inventory.domain.BookCopy;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookCopyRepository extends JpaRepository<BookCopy, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM BookCopy c WHERE c.id = :id")
    Optional<BookCopy> findByIdForUpdate(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM BookCopy c WHERE c.institutionId = :instId AND (c.accessionNumber = :code OR c.barcode = :code OR c.qrCode = :code)")
    Optional<BookCopy> findByCodeForUpdate(@Param("instId") UUID institutionId, @Param("code") String code);

    Optional<BookCopy> findByInstitutionIdAndAccessionNumber(UUID institutionId, String accessionNumber);
    Optional<BookCopy> findByInstitutionIdAndBarcode(UUID institutionId, String barcode);
    boolean existsByInstitutionIdAndAccessionNumber(UUID institutionId, String accessionNumber);
    List<BookCopy> findByEditionIdOrderByAccessionNumberAsc(UUID editionId);
    List<BookCopy> findByBranchIdAndStatus(UUID branchId, String status);

    @Query("""
            SELECT c FROM BookCopy c
            WHERE c.institutionId = :instId
              AND (:branchId IS NULL OR c.branchId = :branchId)
              AND (:status IS NULL OR c.status = :status)
            ORDER BY c.createdAt DESC
            """)
    Page<BookCopy> searchCopies(
            @Param("instId") UUID institutionId,
            @Param("branchId") UUID branchId,
            @Param("status") String status,
            Pageable pageable
    );

    @Query("SELECT COUNT(c) FROM BookCopy c WHERE c.editionId IN (SELECT e.id FROM BookEdition e WHERE e.titleId = :titleId) AND (:branchId IS NULL OR c.branchId = :branchId) AND c.status = 'AVAILABLE'")
    long countAvailableByTitleAndBranch(@Param("titleId") UUID titleId, @Param("branchId") UUID branchId);

    @Query("SELECT COUNT(c) FROM BookCopy c WHERE c.editionId IN (SELECT e.id FROM BookEdition e WHERE e.titleId = :titleId)")
    long countTotalByTitle(@Param("titleId") UUID titleId);

    long countByInstitutionId(UUID institutionId);
    long countByInstitutionIdAndStatus(UUID institutionId, String status);
}
