package com.libraryos.inventory.repository;

import com.libraryos.inventory.domain.Shelf;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ShelfRepository extends JpaRepository<Shelf, UUID> {
    List<Shelf> findByBranchIdOrderByRackCodeAscShelfCodeAsc(UUID branchId);
}
