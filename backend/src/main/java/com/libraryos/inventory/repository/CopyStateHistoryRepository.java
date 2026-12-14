package com.libraryos.inventory.repository;

import com.libraryos.inventory.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CopyStateHistoryRepository extends JpaRepository<CopyStateHistory, UUID> {
    List<CopyStateHistory> findByCopyIdOrderByChangedAtDesc(UUID copyId);
}
