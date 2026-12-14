package com.libraryos.catalog.repository;

import com.libraryos.catalog.domain.SearchQuery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface SearchQueryRepository extends JpaRepository<SearchQuery, UUID> {

    @Query(value = """
            SELECT query_text FROM search_queries
            WHERE institution_id = :instId
            GROUP BY query_text
            ORDER BY COUNT(*) DESC
            LIMIT 8
            """, nativeQuery = true)
    List<String> findPopularSearches(@Param("instId") UUID institutionId);

    List<SearchQuery> findTop8ByUserIdOrderByCreatedAtDesc(UUID userId);
}
