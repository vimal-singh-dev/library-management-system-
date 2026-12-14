package com.libraryos.finance.repository;

import com.libraryos.finance.domain.Payment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {
    Optional<Payment> findByIdempotencyKey(String idempotencyKey);
    Optional<Payment> findByProviderOrderId(String providerOrderId);
    Page<Payment> findByMemberIdOrderByCreatedAtDesc(UUID memberId, Pageable pageable);
    Page<Payment> findByInstitutionIdOrderByCreatedAtDesc(UUID institutionId, Pageable pageable);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.institutionId = :instId AND p.status IN ('SUCCEEDED', 'PARTIALLY_REFUNDED')")
    BigDecimal sumCollectedByInstitution(@Param("instId") UUID institutionId);
}
