package com.libraryos.seating.repository;

import com.libraryos.seating.domain.MembershipPaymentAllocation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface MembershipPaymentAllocationRepository extends JpaRepository<MembershipPaymentAllocation, UUID> {
    List<MembershipPaymentAllocation> findByInvoiceIdOrderByCreatedAtDesc(UUID invoiceId);
    List<MembershipPaymentAllocation> findByPaymentId(UUID paymentId);
}
