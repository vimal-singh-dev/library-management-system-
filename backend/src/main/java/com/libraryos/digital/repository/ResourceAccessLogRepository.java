package com.libraryos.digital.repository;

import com.libraryos.digital.domain.ResourceAccessLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ResourceAccessLogRepository extends JpaRepository<ResourceAccessLog, UUID> {
    List<ResourceAccessLog> findByResourceIdOrderByAccessedAtDesc(UUID resourceId);
}
