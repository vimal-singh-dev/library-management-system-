package com.libraryos.catalog.repository;

import com.libraryos.catalog.domain.Publisher;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PublisherRepository extends JpaRepository<Publisher, UUID> {
    List<Publisher> findByInstitutionIdOrderByNameAsc(UUID institutionId);
    Optional<Publisher> findByInstitutionIdAndNameIgnoreCase(UUID institutionId, String name);
}
