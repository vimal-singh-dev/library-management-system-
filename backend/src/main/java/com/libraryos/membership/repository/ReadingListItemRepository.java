package com.libraryos.membership.repository;

import com.libraryos.membership.domain.ReadingListItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ReadingListItemRepository extends JpaRepository<ReadingListItem, UUID> {
    List<ReadingListItem> findByReadingListIdOrderByAddedAtDesc(UUID readingListId);
    void deleteByReadingListIdAndTitleId(UUID readingListId, UUID titleId);
}
