package com.libraryos.catalog.repository;

import com.libraryos.catalog.domain.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryRepository extends JpaRepository<Category, UUID> {
    List<Category> findByInstitutionIdOrderByNameAsc(UUID institutionId);
    Optional<Category> findByInstitutionIdAndCodeIgnoreCase(UUID institutionId, String code);
}
