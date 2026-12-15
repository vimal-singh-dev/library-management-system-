package com.libraryos.catalog.repository;

import com.libraryos.catalog.domain.BookTitle;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface BookTitleRepository extends JpaRepository<BookTitle, UUID> {

    @Query(value = """
            SELECT bt.*
            FROM book_titles bt
            LEFT JOIN book_editions be ON be.title_id = bt.id
            LEFT JOIN book_copies bc ON bc.edition_id = be.id
            LEFT JOIN book_authors ba ON ba.title_id = bt.id
            LEFT JOIN authors a ON a.id = ba.author_id
            LEFT JOIN publishers p ON p.id = be.publisher_id
            WHERE bt.institution_id = :instId
              AND bt.archived_at IS NULL
              AND (
                CAST(:q AS text) IS NULL OR :q = '' OR
                bt.search_vector @@ plainto_tsquery('english', :q) OR
                similarity(bt.title, :q) > 0.2 OR
                LOWER(bt.title) LIKE LOWER(CONCAT('%', :q, '%')) OR
                LOWER(COALESCE(a.name, '')) LIKE LOWER(CONCAT('%', :q, '%')) OR
                LOWER(COALESCE(be.isbn13, '')) LIKE LOWER(CONCAT('%', :q, '%')) OR
                LOWER(COALESCE(be.isbn10, '')) LIKE LOWER(CONCAT('%', :q, '%')) OR
                LOWER(COALESCE(p.name, '')) LIKE LOWER(CONCAT('%', :q, '%'))
              )
              AND (CAST(:categoryId AS uuid) IS NULL OR bt.category_id = CAST(:categoryId AS uuid))
              AND (CAST(:branchId AS uuid) IS NULL OR bc.branch_id = CAST(:branchId AS uuid))
              AND (CAST(:language AS text) IS NULL OR :language = '' OR LOWER(be.language) = LOWER(:language))
              AND (CAST(:yearFrom AS int) IS NULL OR be.publication_year >= :yearFrom)
              AND (CAST(:yearTo AS int) IS NULL OR be.publication_year <= :yearTo)
              AND (:availableOnly = FALSE OR bc.status = 'AVAILABLE')
            GROUP BY bt.id
            ORDER BY
              CASE WHEN CAST(:q AS text) IS NULL OR :q = '' THEN 0.0
                   ELSE (
                     CASE WHEN LOWER(bt.title) LIKE LOWER(CONCAT('%', :q, '%')) THEN 2.0 ELSE 0.0 END
                     + ts_rank(bt.search_vector, plainto_tsquery('english', :q))
                     + similarity(bt.title, :q)
                   )
              END DESC,
              bt.created_at DESC
            """,
            countQuery = """
            SELECT COUNT(DISTINCT bt.id)
            FROM book_titles bt
            LEFT JOIN book_editions be ON be.title_id = bt.id
            LEFT JOIN book_copies bc ON bc.edition_id = be.id
            LEFT JOIN book_authors ba ON ba.title_id = bt.id
            LEFT JOIN authors a ON a.id = ba.author_id
            LEFT JOIN publishers p ON p.id = be.publisher_id
            WHERE bt.institution_id = :instId
              AND bt.archived_at IS NULL
              AND (
                CAST(:q AS text) IS NULL OR :q = '' OR
                bt.search_vector @@ plainto_tsquery('english', :q) OR
                similarity(bt.title, :q) > 0.2 OR
                LOWER(bt.title) LIKE LOWER(CONCAT('%', :q, '%')) OR
                LOWER(COALESCE(a.name, '')) LIKE LOWER(CONCAT('%', :q, '%')) OR
                LOWER(COALESCE(be.isbn13, '')) LIKE LOWER(CONCAT('%', :q, '%')) OR
                LOWER(COALESCE(be.isbn10, '')) LIKE LOWER(CONCAT('%', :q, '%')) OR
                LOWER(COALESCE(p.name, '')) LIKE LOWER(CONCAT('%', :q, '%'))
              )
              AND (CAST(:categoryId AS uuid) IS NULL OR bt.category_id = CAST(:categoryId AS uuid))
              AND (CAST(:branchId AS uuid) IS NULL OR bc.branch_id = CAST(:branchId AS uuid))
              AND (CAST(:language AS text) IS NULL OR :language = '' OR LOWER(be.language) = LOWER(:language))
              AND (CAST(:yearFrom AS int) IS NULL OR be.publication_year >= :yearFrom)
              AND (CAST(:yearTo AS int) IS NULL OR be.publication_year <= :yearTo)
              AND (:availableOnly = FALSE OR bc.status = 'AVAILABLE')
            """,
            nativeQuery = true)
    Page<BookTitle> searchCatalog(
            @Param("instId") UUID institutionId,
            @Param("q") String q,
            @Param("categoryId") UUID categoryId,
            @Param("branchId") UUID branchId,
            @Param("language") String language,
            @Param("yearFrom") Integer yearFrom,
            @Param("yearTo") Integer yearTo,
            @Param("availableOnly") boolean availableOnly,
            Pageable pageable
    );

    @Query(value = """
            SELECT DISTINCT bt.title FROM book_titles bt
            WHERE bt.institution_id = :instId AND bt.archived_at IS NULL
              AND LOWER(bt.title) LIKE LOWER(CONCAT('%', :prefix, '%'))
            ORDER BY bt.title ASC LIMIT 10
            """, nativeQuery = true)
    List<String> autocompleteTitles(@Param("instId") UUID institutionId, @Param("prefix") String prefix);

    List<BookTitle> findTop6ByInstitutionIdAndCategoryIdAndIdNotAndArchivedAtIsNullOrderByCreatedAtDesc(
            UUID institutionId, UUID categoryId, UUID excludeId);

    long countByInstitutionIdAndArchivedAtIsNull(UUID institutionId);
}
