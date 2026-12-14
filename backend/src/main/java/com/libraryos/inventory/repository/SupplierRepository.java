package com.libraryos.inventory.repository;

import com.libraryos.inventory.domain.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SupplierRepository extends JpaRepository<Supplier, UUID> {
    List<Supplier> findByInstitutionIdOrderByNameAsc(UUID institutionId);
}
