package com.libraryos.catalog.controller;

import com.libraryos.catalog.domain.*;
import com.libraryos.catalog.repository.*;
import com.libraryos.catalog.service.BarcodeQrService;
import com.libraryos.catalog.service.CatalogImportExportService;
import com.libraryos.catalog.service.CatalogImportExportService.*;
import com.libraryos.catalog.service.CatalogService;
import com.libraryos.catalog.service.CatalogService.*;
import com.libraryos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class CatalogController {

    private final CatalogService catalogService;
    private final CatalogImportExportService importExportService;
    private final BarcodeQrService barcodeQrService;
    private final AuthorRepository authorRepository;
    private final CategoryRepository categoryRepository;
    private final PublisherRepository publisherRepository;

    public CatalogController(
            CatalogService catalogService,
            CatalogImportExportService importExportService,
            BarcodeQrService barcodeQrService,
            AuthorRepository authorRepository,
            CategoryRepository categoryRepository,
            PublisherRepository publisherRepository
    ) {
        this.catalogService = catalogService;
        this.importExportService = importExportService;
        this.barcodeQrService = barcodeQrService;
        this.authorRepository = authorRepository;
        this.categoryRepository = categoryRepository;
        this.publisherRepository = publisherRepository;
    }

    public record CreateBookRequest(
            @NotBlank String title, String subtitle, UUID categoryId, String deweyCode, String classificationSystem,
            String subject, String keywords, String description, String resourceType, List<String> authorNames,
            String publisherName, String isbn10, String isbn13, String editionLabel,
            Integer publicationYear, LocalDate publicationDate, String language, Integer pages
    ) {}
    public record CategoryRequest(@NotBlank String code, @NotBlank String name, String description, UUID parentId) {}
    public record AuthorRequest(@NotBlank String name, String biography, String orcid) {}

    @GetMapping("/books")
    public Page<BookSummaryDto> searchBooks(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) String language,
            @RequestParam(required = false) Integer yearFrom,
            @RequestParam(required = false) Integer yearTo,
            @RequestParam(defaultValue = "false") boolean availableOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return catalogService.searchCatalog(q, categoryId, branchId, language, yearFrom, yearTo, availableOnly,
                PageRequest.of(page, Math.min(size, 100)));
    }

    @GetMapping("/books/{id}")
    public BookDetailDto getBook(@PathVariable UUID id) {
        return catalogService.getBookDetail(id);
    }

    @GetMapping("/books/autocomplete")
    public List<String> autocomplete(@RequestParam String q) {
        return catalogService.autocomplete(q);
    }

    @GetMapping("/books/suggestions")
    public Map<String, List<String>> suggestions() {
        return catalogService.searchSuggestions();
    }

    @GetMapping("/books/isbn-lookup/{isbn}")
    @PreAuthorize("hasAuthority('CATALOG_WRITE')")
    public IsbnLookupResponse isbnLookup(@PathVariable String isbn) {
        return importExportService.lookupExternalIsbn(isbn);
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CATALOG_WRITE')")
    public BookSummaryDto createBook(@Valid @RequestBody CreateBookRequest req) {
        return catalogService.createBookWithEdition(new CreateBookCommand(
                req.title(), req.subtitle(), req.categoryId(), req.deweyCode(), req.classificationSystem(),
                req.subject(), req.keywords(), req.description(), req.resourceType(), req.authorNames(),
                req.publisherName(), req.isbn10(), req.isbn13(), req.editionLabel(),
                req.publicationYear(), req.publicationDate(), req.language(), req.pages()
        ));
    }

    @DeleteMapping("/books/{id}")
    @PreAuthorize("hasAuthority('CATALOG_WRITE')")
    public BookTitle archiveBook(@PathVariable UUID id) {
        return catalogService.archiveTitle(id);
    }

    @PostMapping(value = "/books/import/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('CATALOG_WRITE')")
    public ImportPreviewResponse previewImport(@RequestPart("file") MultipartFile file) {
        return importExportService.previewUpload(file);
    }

    @PostMapping(value = "/books/import/commit", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('CATALOG_WRITE')")
    public ImportCommitResponse commitImport(@RequestPart("file") MultipartFile file,
                                             @RequestParam(required = false) UUID branchId) {
        return importExportService.commitUpload(file, branchId);
    }

    @GetMapping("/books/export/csv")
    @PreAuthorize("hasAuthority('CATALOG_READ')")
    public ResponseEntity<byte[]> exportCsv() {
        byte[] data = importExportService.exportCatalogCsv(catalogService.resolveInstitutionId());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=libraryos-catalog.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(data);
    }

    @GetMapping("/books/export/excel")
    @PreAuthorize("hasAuthority('CATALOG_READ')")
    public ResponseEntity<byte[]> exportExcel() {
        byte[] data = importExportService.exportCatalogExcel(catalogService.resolveInstitutionId());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=libraryos-catalog.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(data);
    }

    @GetMapping("/books/export/marc21")
    @PreAuthorize("hasAuthority('CATALOG_WRITE')")
    public ResponseEntity<String> exportMarc21() {
        String marc = importExportService.exportMarc21Mnemonic(catalogService.resolveInstitutionId());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=libraryos-catalog.mrk")
                .contentType(MediaType.TEXT_PLAIN)
                .body(marc);
    }

    @GetMapping(value = "/books/barcode/{code}.png", produces = MediaType.IMAGE_PNG_VALUE)
    public byte[] barcodePng(@PathVariable String code) {
        return barcodeQrService.generateBarcodePng(code, 260, 70);
    }

    @GetMapping(value = "/books/qr/{code}.png", produces = MediaType.IMAGE_PNG_VALUE)
    public byte[] qrPng(@PathVariable String code) {
        return barcodeQrService.generateQrPng(code, 200);
    }

    @PostMapping(value = "/books/labels.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasAnyAuthority('CATALOG_WRITE', 'INVENTORY_MANAGE')")
    public ResponseEntity<byte[]> printableLabels(@RequestBody List<BarcodeQrService.LabelItem> items) {
        byte[] pdf = barcodeQrService.generatePrintableLabelsPdf(items);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=libraryos-labels.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @GetMapping("/authors")
    public List<Author> listAuthors() {
        return authorRepository.findByInstitutionIdOrderByNameAsc(catalogService.resolveInstitutionId());
    }

    @PostMapping("/authors")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CATALOG_WRITE')")
    public Author createAuthor(@Valid @RequestBody AuthorRequest req) {
        var actor = SecurityUtils.requirePrincipal();
        Author a = new Author();
        a.setInstitutionId(actor.getInstitutionId());
        a.setName(req.name().trim());
        a.setBiography(req.biography());
        a.setOrcid(req.orcid());
        return authorRepository.save(a);
    }

    @GetMapping("/categories")
    public List<Category> listCategories() {
        return categoryRepository.findByInstitutionIdOrderByNameAsc(catalogService.resolveInstitutionId());
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CATALOG_WRITE')")
    public Category createCategory(@Valid @RequestBody CategoryRequest req) {
        var actor = SecurityUtils.requirePrincipal();
        Category c = new Category();
        c.setInstitutionId(actor.getInstitutionId());
        c.setParentId(req.parentId());
        c.setCode(req.code().trim().toUpperCase());
        c.setName(req.name().trim());
        c.setDescription(req.description());
        return categoryRepository.save(c);
    }

    @GetMapping("/publishers")
    public List<Publisher> listPublishers() {
        return publisherRepository.findByInstitutionIdOrderByNameAsc(catalogService.resolveInstitutionId());
    }
}
