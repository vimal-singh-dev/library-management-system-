package com.libraryos.membership.repository;

import com.libraryos.membership.domain.DpdpRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DpdpRequestRepository extends JpaRepository<DpdpRequest, UUID> {
    List<DpdpRequest> findByUserIdOrderByRequestedAtDesc(UUID userId);
}
