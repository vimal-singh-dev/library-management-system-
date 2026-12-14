package com.libraryos.seating.repository;

import com.libraryos.seating.domain.ReminderDelivery;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface ReminderDeliveryRepository extends JpaRepository<ReminderDelivery, UUID> {
    boolean existsByDedupKey(String dedupKey);
    List<ReminderDelivery> findByInvoiceIdOrderBySentAtDesc(UUID invoiceId);
    List<ReminderDelivery> findTop100ByOrderBySentAtDesc();
}
