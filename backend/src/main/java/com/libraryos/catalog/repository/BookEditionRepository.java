package com.libraryos.catalog.repository;

import com.libraryos.catalog.domain.BookEdition;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookEditionRepository extends JpaRepository<BookEdition, UUID> {
    List<BookEdition> findByTitleIdOrderByPublicationYearDesc(UUID titleId);
    Optional<BookEdition> findFirstByIsbn13(String isbn13);
    Optional<BookEdition> findFirstByIsbn10(String isbn10);
}
