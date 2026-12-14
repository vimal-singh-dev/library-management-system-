package com.libraryos.membership.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "reading_list_items")
public class ReadingListItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID readingListId;

    @Column(nullable = false)
    private UUID titleId;

    private String notes;

    @Column(nullable = false)
    private Instant addedAt = Instant.now();

    public UUID getId() { return id; }
    public UUID getReadingListId() { return readingListId; }
    public void setReadingListId(UUID readingListId) { this.readingListId = readingListId; }
    public UUID getTitleId() { return titleId; }
    public void setTitleId(UUID titleId) { this.titleId = titleId; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Instant getAddedAt() { return addedAt; }
}
