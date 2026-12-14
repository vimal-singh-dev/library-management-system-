package com.libraryos.seating.repository;

import com.libraryos.seating.domain.MembershipInvoice;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MembershipInvoiceRepository extends JpaRepository<MembershipInvoice, UUID> {
    List<MembershipInvoice> findByBranchIdOrderByCreatedAtDesc(UUID branchId);
    List<MembershipInvoice> findByMemberIdOrderByCreatedAtDesc(UUID memberId);
    List<MembershipInvoice> findBySeatMembershipIdOrderByCreatedAtDesc(UUID seatMembershipId);
    List<MembershipInvoice> findByStatusIn(Collection<String> statuses);
    Optional<MembershipInvoice> findByInvoiceNumber(String invoiceNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM MembershipInvoice i WHERE i.id = :id")
    Optional<MembershipInvoice> findByIdForUpdate(@Param("id") UUID id);
}
