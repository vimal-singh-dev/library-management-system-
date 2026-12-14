package com.libraryos.notification.repository;

import com.libraryos.notification.domain.OutboxEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {
    boolean existsByDedupKey(String dedupKey);
    List<OutboxEvent> findTop50ByStatusAndNextRetryAtLessThanEqualOrderByCreatedAtAsc(String status, Instant now);
    Page<OutboxEvent> findByInstitutionIdOrderByCreatedAtDesc(UUID institutionId, Pageable pageable);
}
