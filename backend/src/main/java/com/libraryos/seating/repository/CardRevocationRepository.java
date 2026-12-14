package com.libraryos.seating.repository;

import com.libraryos.seating.domain.CardRevocation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface CardRevocationRepository extends JpaRepository<CardRevocation, UUID> {
    List<CardRevocation> findByCardIdOrderByRevokedAtDesc(UUID cardId);
}
