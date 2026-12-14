package com.libraryos.inventory.repository;

import com.libraryos.inventory.domain.BookTransfer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BookTransferRepository extends JpaRepository<BookTransfer, UUID> {
    List<BookTransfer> findByInstitutionIdOrderByInitiatedAtDesc(UUID institutionId);
}
