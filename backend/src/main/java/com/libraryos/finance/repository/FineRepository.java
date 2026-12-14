package com.libraryos.finance.repository;

import com.libraryos.finance.domain.Fine;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface FineRepository extends JpaRepository<Fine, UUID> {
    List<Fine> findByMemberIdAndStatusInOrderByCreatedAtAsc(UUID memberId, List<String> statuses);
    Page<Fine> findByMemberIdOrderByCreatedAtDesc(UUID memberId, Pageable pageable);
    Page<Fine> findByInstitutionIdOrderByCreatedAtDesc(UUID institutionId, Pageable pageable);

    @Query("SELECT COALESCE(SUM(f.amount - f.paidAmount - f.waivedAmount), 0) FROM Fine f WHERE f.memberId = :memberId AND f.status IN ('UNPAID', 'PARTIALLY_PAID')")
    BigDecimal sumOutstandingByMember(@Param("memberId") UUID memberId);

    @Query("SELECT COALESCE(SUM(f.amount - f.paidAmount - f.waivedAmount), 0) FROM Fine f WHERE f.institutionId = :instId AND f.status IN ('UNPAID', 'PARTIALLY_PAID')")
    BigDecimal sumTotalOutstandingByInstitution(@Param("instId") UUID institutionId);
}
