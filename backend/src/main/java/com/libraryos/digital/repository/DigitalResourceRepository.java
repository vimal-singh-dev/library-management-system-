package com.libraryos.digital.repository;

import com.libraryos.digital.domain.DigitalResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface DigitalResourceRepository extends JpaRepository<DigitalResource, UUID> {
    Page<DigitalResource> findByInstitutionIdOrderByCreatedAtDesc(UUID institutionId, Pageable pageable);
    Page<DigitalResource> findByInstitutionIdAndAccessLevelOrderByCreatedAtDesc(UUID institutionId, String accessLevel, Pageable pageable);
}
