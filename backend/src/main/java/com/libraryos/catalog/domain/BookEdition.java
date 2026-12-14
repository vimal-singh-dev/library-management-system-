package com.libraryos.catalog.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "book_editions")
public class BookEdition {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID titleId;

    private UUID publisherId;
    private String isbn10;
    private String isbn13;
    private String editionLabel;
    private Integer publicationYear;
    private LocalDate publicationDate;

    @Column(nullable = false)
    private String language = "English";

    private Integer pages;
    private String coverObjectKey;

    @Column(name = "marc21_raw")
    private String marc21Raw;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @Version
    private Long version;

    public UUID getId() { return id; }
    public UUID getTitleId() { return titleId; }
    public void setTitleId(UUID titleId) { this.titleId = titleId; }
    public UUID getPublisherId() { return publisherId; }
    public void setPublisherId(UUID publisherId) { this.publisherId = publisherId; }
    public String getIsbn10() { return isbn10; }
    public void setIsbn10(String isbn10) { this.isbn10 = isbn10; }
    public String getIsbn13() { return isbn13; }
    public void setIsbn13(String isbn13) { this.isbn13 = isbn13; }
    public String getEditionLabel() { return editionLabel; }
    public void setEditionLabel(String editionLabel) { this.editionLabel = editionLabel; }
    public Integer getPublicationYear() { return publicationYear; }
    public void setPublicationYear(Integer publicationYear) { this.publicationYear = publicationYear; }
    public LocalDate getPublicationDate() { return publicationDate; }
    public void setPublicationDate(LocalDate publicationDate) { this.publicationDate = publicationDate; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public Integer getPages() { return pages; }
    public void setPages(Integer pages) { this.pages = pages; }
    public String getCoverObjectKey() { return coverObjectKey; }
    public void setCoverObjectKey(String coverObjectKey) { this.coverObjectKey = coverObjectKey; }
    public String getMarc21Raw() { return marc21Raw; }
    public void setMarc21Raw(String marc21Raw) { this.marc21Raw = marc21Raw; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public Long getVersion() { return version; }
}
