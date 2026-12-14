package com.libraryos.catalog.service;

import com.libraryos.catalog.domain.*;
import com.libraryos.catalog.repository.*;
import com.libraryos.iam.repository.InstitutionRepository;
import com.libraryos.inventory.domain.BookCopy;
import com.libraryos.inventory.repository.BookCopyRepository;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.exception.ResourceNotFoundException;
import com.libraryos.shared.security.SecurityUtils;
import com.libraryos.shared.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
public class CatalogService {

    private final BookTitleRepository titleRepository;
    private final BookEditionRepository editionRepository;
    private final BookCopyRepository copyRepository;
    private final AuthorRepository authorRepository;
    private final PublisherRepository publisherRepository;
    private final CategoryRepository categoryRepository;
    private final SearchQueryRepository searchQueryRepository;
    private final InstitutionRepository institutionRepository;
    private final AuditService auditService;

    public CatalogService(
            BookTitleRepository titleRepository,
            BookEditionRepository editionRepository,
            BookCopyRepository copyRepository,
            AuthorRepository authorRepository,
            PublisherRepository publisherRepository,
            CategoryRepository categoryRepository,
            SearchQueryRepository searchQueryRepository,
            InstitutionRepository institutionRepository,
            AuditService auditService
    ) {
        this.titleRepository = titleRepository;
        this.editionRepository = editionRepository;
        this.copyRepository = copyRepository;
        this.authorRepository = authorRepository;
        this.publisherRepository = publisherRepository;
        this.categoryRepository = categoryRepository;
        this.searchQueryRepository = searchQueryRepository;
        this.institutionRepository = institutionRepository;
        this.auditService = auditService;
    }

    public record BookSummaryDto(
            UUID id,
            String title,
            String subtitle,
            String deweyCode,
            String subject,
            String resourceType,
            UUID categoryId,
            List<String> authors,
            String primaryIsbn13,
            Integer publicationYear,
            String language,
            long totalCopies,
            long availableCopies
    ) {}

    public record BookDetailDto(
            BookTitle title,
            List<BookEdition> editions,
            List<BookCopy> copies,
            List<BookSummaryDto> relatedBooks
    ) {}

    public record CreateBookCommand(
            String title, String subtitle, UUID categoryId, String deweyCode, String classificationSystem,
            String subject, String keywords, String description, String resourceType, List<String> authorNames,
            String publisherName, String isbn10, String isbn13, String editionLabel,
            Integer publicationYear, LocalDate publicationDate, String language, Integer pages
    ) {}

    @Transactional
    public Page<BookSummaryDto> searchCatalog(
            String q, UUID categoryId, UUID branchId, String language,
            Integer yearFrom, Integer yearTo, boolean availableOnly, Pageable pageable
    ) {
        UUID instId = resolveInstitutionId();
        Page<BookTitle> page = titleRepository.searchCatalog(instId, q, categoryId, branchId, language, yearFrom, yearTo, availableOnly, pageable);

        if (q != null && !q.isBlank()) {
            SearchQuery sq = new SearchQuery();
            sq.setInstitutionId(instId);
            SecurityUtils.getCurrentPrincipal().ifPresent(p -> sq.setUserId(p.getUserId()));
            sq.setQueryText(q.trim().toLowerCase());
            sq.setResultCount((int) page.getTotalElements());
            searchQueryRepository.save(sq);
        }

        return page.map(bt -> toSummary(bt, branchId));
    }

    @Transactional(readOnly = true)
    public BookDetailDto getBookDetail(UUID titleId) {
        BookTitle bt = titleRepository.findById(titleId)
                .orElseThrow(() -> new ResourceNotFoundException("Book title not found"));
        List<BookEdition> editions = editionRepository.findByTitleIdOrderByPublicationYearDesc(titleId);
        List<BookCopy> copies = editions.stream()
                .flatMap(e -> copyRepository.findByEditionIdOrderByAccessionNumberAsc(e.getId()).stream())
                .toList();
        List<BookSummaryDto> related = bt.getCategoryId() != null
                ? titleRepository.findTop6ByInstitutionIdAndCategoryIdAndIdNotAndArchivedAtIsNullOrderByCreatedAtDesc(
                        bt.getInstitutionId(), bt.getCategoryId(), titleId)
                        .stream().map(r -> toSummary(r, null)).toList()
                : List.of();
        return new BookDetailDto(bt, editions, copies, related);
    }

    @Transactional
    public BookSummaryDto createBookWithEdition(CreateBookCommand cmd) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        UUID instId = actor.getInstitutionId();

        List<Author> authors = new ArrayList<>();
        if (cmd.authorNames() != null) {
            for (String name : cmd.authorNames()) {
                if (name == null || name.isBlank()) continue;
                Author author = authorRepository.findByInstitutionIdAndNameIgnoreCase(instId, name.trim())
                        .orElseGet(() -> {
                            Author na = new Author();
                            na.setInstitutionId(instId);
                            na.setName(name.trim());
                            return authorRepository.save(na);
                        });
                authors.add(author);
            }
        }

        Publisher pub = null;
        if (cmd.publisherName() != null && !cmd.publisherName().isBlank()) {
            pub = publisherRepository.findByInstitutionIdAndNameIgnoreCase(instId, cmd.publisherName().trim())
                    .orElseGet(() -> {
                        Publisher np = new Publisher();
                        np.setInstitutionId(instId);
                        np.setName(cmd.publisherName().trim());
                        return publisherRepository.save(np);
                    });
        }

        BookTitle bt = new BookTitle();
        bt.setInstitutionId(instId);
        bt.setCategoryId(cmd.categoryId());
        bt.setTitle(cmd.title().trim());
        bt.setSubtitle(cmd.subtitle());
        bt.setDeweyCode(cmd.deweyCode());
        bt.setClassificationSystem(cmd.classificationSystem() != null ? cmd.classificationSystem() : "DEWEY");
        bt.setSubject(cmd.subject());
        bt.setKeywords(cmd.keywords());
        bt.setDescription(cmd.description());
        bt.setResourceType(cmd.resourceType() != null ? cmd.resourceType().toUpperCase() : "BOOK");
        bt.setAuthors(authors);
        String authorText = authors.stream().map(Author::getName).reduce((a, b) -> a + " " + b).orElse("");
        bt.setSearchText(authorText + " " + Objects.toString(cmd.publisherName(), "") + " " + Objects.toString(cmd.isbn13(), ""));
        BookTitle savedTitle = titleRepository.save(bt);

        BookEdition be = new BookEdition();
        be.setTitleId(savedTitle.getId());
        be.setPublisherId(pub != null ? pub.getId() : null);
        be.setIsbn10(cmd.isbn10());
        be.setIsbn13(cmd.isbn13());
        be.setEditionLabel(cmd.editionLabel());
        be.setPublicationYear(cmd.publicationYear());
        be.setPublicationDate(cmd.publicationDate());
        be.setLanguage(cmd.language() != null ? cmd.language() : "English");
        be.setPages(cmd.pages());
        editionRepository.save(be);

        auditService.log("BOOK_TITLE_CREATED", "BOOK_TITLE", savedTitle.getId().toString(), Map.of("title", savedTitle.getTitle()));
        return toSummary(savedTitle, null);
    }

    @Transactional
    public BookTitle archiveTitle(UUID titleId) {
        BookTitle bt = titleRepository.findById(titleId)
                .orElseThrow(() -> new ResourceNotFoundException("Book title not found"));
        SecurityUtils.assertInstitutionAccess(bt.getInstitutionId());
        bt.setArchivedAt(Instant.now());
        bt.setUpdatedAt(Instant.now());
        BookTitle saved = titleRepository.save(bt);
        auditService.log("BOOK_TITLE_ARCHIVED", "BOOK_TITLE", titleId.toString(), Map.of());
        return saved;
    }

    @Transactional(readOnly = true)
    public List<String> autocomplete(String prefix) {
        if (prefix == null || prefix.isBlank()) return List.of();
        return titleRepository.autocompleteTitles(resolveInstitutionId(), prefix.trim());
    }

    @Transactional(readOnly = true)
    public Map<String, List<String>> searchSuggestions() {
        UUID instId = resolveInstitutionId();
        List<String> popular = searchQueryRepository.findPopularSearches(instId);
        List<String> recent = SecurityUtils.getCurrentPrincipal()
                .map(p -> searchQueryRepository.findTop8ByUserIdOrderByCreatedAtDesc(p.getUserId())
                        .stream().map(SearchQuery::getQueryText).distinct().toList())
                .orElse(List.of());
        return Map.of("popular", popular, "recent", recent);
    }

    public BookSummaryDto toSummary(BookTitle bt, UUID branchId) {
        List<BookEdition> editions = editionRepository.findByTitleIdOrderByPublicationYearDesc(bt.getId());
        BookEdition primary = editions.isEmpty() ? null : editions.get(0);
        long total = copyRepository.countTotalByTitle(bt.getId());
        long avail = copyRepository.countAvailableByTitleAndBranch(bt.getId(), branchId);
        return new BookSummaryDto(
                bt.getId(),
                bt.getTitle(),
                bt.getSubtitle(),
                bt.getDeweyCode(),
                bt.getSubject(),
                bt.getResourceType(),
                bt.getCategoryId(),
                bt.getAuthors().stream().map(Author::getName).toList(),
                primary != null ? primary.getIsbn13() : null,
                primary != null ? primary.getPublicationYear() : null,
                primary != null ? primary.getLanguage() : "English",
                total,
                avail
        );
    }

    public UUID resolveInstitutionId() {
        return SecurityUtils.getCurrentPrincipal()
                .map(UserPrincipal::getInstitutionId)
                .orElseGet(() -> institutionRepository.findAll().stream().findFirst()
                        .orElseThrow(() -> new ResourceNotFoundException("No institution configured"))
                        .getId());
    }
}
