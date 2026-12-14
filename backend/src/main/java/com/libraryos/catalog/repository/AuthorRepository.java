package com.libraryos.catalog.repository;

import com.libraryos.catalog.domain.Author;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AuthorRepository extends JpaRepository<Author, UUID> {
    List<Author> findByInstitutionIdOrderByNameAsc(UUID institutionId);
    Optional<Author> findByInstitutionIdAndNameIgnoreCase(UUID institutionId, String name);
}
