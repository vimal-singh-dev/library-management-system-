package com.libraryos.seating.repository;

import com.libraryos.seating.domain.MembershipInvoiceItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface MembershipInvoiceItemRepository extends JpaRepository<MembershipInvoiceItem, UUID> {
    List<MembershipInvoiceItem> findByInvoiceId(UUID invoiceId);
}
