package com.libraryos.catalog.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.libraryos.catalog.domain.*;
import com.libraryos.catalog.repository.*;
import com.libraryos.inventory.domain.BookCopy;
import com.libraryos.inventory.repository.BookCopyRepository;
import com.libraryos.shared.exception.BusinessException;
import com.libraryos.shared.security.SecurityUtils;
import com.libraryos.shared.security.UserPrincipal;
import com.opencsv.CSVReaderHeaderAware;
import com.opencsv.CSVWriter;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.*;

@Service
public class CatalogImportExportService {

    private final BookTitleRepository titleRepository;
    private final BookEditionRepository editionRepository;
    private final BookCopyRepository copyRepository;
    private final AuthorRepository authorRepository;
    private final PublisherRepository publisherRepository;
    private final CategoryRepository categoryRepository;
    private final ObjectMapper objectMapper;

    public CatalogImportExportService(
            BookTitleRepository titleRepository,
            BookEditionRepository editionRepository,
            BookCopyRepository copyRepository,
            AuthorRepository authorRepository,
            PublisherRepository publisherRepository,
            CategoryRepository categoryRepository,
            ObjectMapper objectMapper
    ) {
        this.titleRepository = titleRepository;
        this.editionRepository = editionRepository;
        this.copyRepository = copyRepository;
        this.authorRepository = authorRepository;
        this.publisherRepository = publisherRepository;
        this.categoryRepository = categoryRepository;
        this.objectMapper = objectMapper;
    }

    public record ImportRowPreview(
            int rowNumber,
            String title,
            String authors,
            String isbn13,
            String publisher,
            Integer publicationYear,
            String categoryCode,
            String accessionNumber,
            int copies,
            boolean valid,
            boolean duplicateIsbn,
            String error
    ) {}

    public record ImportPreviewResponse(int totalRows, int validRows, int invalidRows, List<ImportRowPreview> rows) {}
    public record ImportCommitResponse(int titlesCreated, int copiesCreated, int skippedRows, List<String> errors) {}
    public record IsbnLookupResponse(String isbn, String title, List<String> authors, String publisher, Integer publishYear, Integer pages, String source, boolean found) {}

    public ImportPreviewResponse previewUpload(MultipartFile file) {
        List<ImportRowPreview> rows = parseRows(file);
        int valid = (int) rows.stream().filter(ImportRowPreview::valid).count();
        return new ImportPreviewResponse(rows.size(), valid, rows.size() - valid, rows);
    }

    @Transactional
    public ImportCommitResponse commitUpload(MultipartFile file, UUID branchId) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        UUID targetBranch = branchId != null ? branchId : actor.getBranchId();
        List<ImportRowPreview> rows = parseRows(file);
        int titlesCreated = 0;
        int copiesCreated = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();

        for (ImportRowPreview row : rows) {
            if (!row.valid()) {
                skipped++;
                errors.add("Row " + row.rowNumber() + ": " + row.error());
                continue;
            }
            Category category = null;
            if (row.categoryCode() != null && !row.categoryCode().isBlank()) {
                category = categoryRepository.findByInstitutionIdAndCodeIgnoreCase(actor.getInstitutionId(), row.categoryCode()).orElse(null);
            }
            Publisher pub = null;
            if (row.publisher() != null && !row.publisher().isBlank()) {
                pub = publisherRepository.findByInstitutionIdAndNameIgnoreCase(actor.getInstitutionId(), row.publisher())
                        .orElseGet(() -> {
                            Publisher p = new Publisher();
                            p.setInstitutionId(actor.getInstitutionId());
                            p.setName(row.publisher());
                            return publisherRepository.save(p);
                        });
            }

            List<Author> authorEntities = new ArrayList<>();
            if (row.authors() != null && !row.authors().isBlank()) {
                for (String authorName : row.authors().split(";")) {
                    String trimmed = authorName.trim();
                    if (trimmed.isEmpty()) continue;
                    Author a = authorRepository.findByInstitutionIdAndNameIgnoreCase(actor.getInstitutionId(), trimmed)
                            .orElseGet(() -> {
                                Author na = new Author();
                                na.setInstitutionId(actor.getInstitutionId());
                                na.setName(trimmed);
                                return authorRepository.save(na);
                            });
                    authorEntities.add(a);
                }
            }

            BookEdition edition = (row.isbn13() != null && !row.isbn13().isBlank())
                    ? editionRepository.findFirstByIsbn13(row.isbn13()).orElse(null)
                    : null;

            if (edition == null) {
                BookTitle bt = new BookTitle();
                bt.setInstitutionId(actor.getInstitutionId());
                bt.setCategoryId(category != null ? category.getId() : null);
                bt.setTitle(row.title());
                bt.setAuthors(authorEntities);
                bt.setSearchText(row.authors() + " " + (row.publisher() != null ? row.publisher() : "") + " " + (row.isbn13() != null ? row.isbn13() : ""));
                BookTitle savedTitle = titleRepository.save(bt);
                titlesCreated++;

                BookEdition be = new BookEdition();
                be.setTitleId(savedTitle.getId());
                be.setPublisherId(pub != null ? pub.getId() : null);
                be.setIsbn13(row.isbn13());
                be.setPublicationYear(row.publicationYear());
                edition = editionRepository.save(be);
            }

            int copyCount = Math.max(1, row.copies());
            for (int c = 0; c < copyCount; c++) {
                String acc = (row.accessionNumber() != null && !row.accessionNumber().isBlank() && copyCount == 1)
                        ? row.accessionNumber().trim().toUpperCase()
                        : "ACC-" + LocalDate.now().getYear() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
                if (copyRepository.existsByInstitutionIdAndAccessionNumber(actor.getInstitutionId(), acc)) {
                    skipped++;
                    errors.add("Row " + row.rowNumber() + ": duplicate accession " + acc);
                    continue;
                }
                BookCopy copy = new BookCopy();
                copy.setInstitutionId(actor.getInstitutionId());
                copy.setEditionId(edition.getId());
                copy.setBranchId(targetBranch);
                copy.setAccessionNumber(acc);
                copy.setBarcode(acc);
                copy.setQrCode("COPY:" + acc);
                copy.setStatus("AVAILABLE");
                copy.setAcquisitionDate(LocalDate.now());
                copy.setAcquisitionCost(BigDecimal.ZERO);
                copyRepository.save(copy);
                copiesCreated++;
            }
        }
        return new ImportCommitResponse(titlesCreated, copiesCreated, skipped, errors);
    }

    public byte[] exportCatalogCsv(UUID institutionId) {
        List<BookTitle> titles = titleRepository.searchCatalog(institutionId, null, null, null, null, null, null, false,
                org.springframework.data.domain.PageRequest.of(0, 5000)).getContent();
        try (StringWriter sw = new StringWriter(); CSVWriter writer = new CSVWriter(sw)) {
            writer.writeNext(new String[]{"id", "title", "subtitle", "authors", "isbn13", "dewey_code", "subject", "total_copies", "available_copies"});
            for (BookTitle bt : titles) {
                List<BookEdition> editions = editionRepository.findByTitleIdOrderByPublicationYearDesc(bt.getId());
                String isbn13 = editions.isEmpty() ? "" : Objects.toString(editions.get(0).getIsbn13(), "");
                String authors = bt.getAuthors().stream().map(Author::getName).reduce((a, b) -> a + "; " + b).orElse("");
                long total = copyRepository.countTotalByTitle(bt.getId());
                long avail = copyRepository.countAvailableByTitleAndBranch(bt.getId(), null);
                writer.writeNext(new String[]{
                        bt.getId().toString(), bt.getTitle(), Objects.toString(bt.getSubtitle(), ""),
                        authors, isbn13, Objects.toString(bt.getDeweyCode(), ""),
                        Objects.toString(bt.getSubject(), ""), String.valueOf(total), String.valueOf(avail)
                });
            }
            writer.flush();
            return sw.toString().getBytes(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to export CSV", e);
        }
    }

    public byte[] exportCatalogExcel(UUID institutionId) {
        List<BookTitle> titles = titleRepository.searchCatalog(institutionId, null, null, null, null, null, null, false,
                org.springframework.data.domain.PageRequest.of(0, 5000)).getContent();
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Catalog");
            Row header = sheet.createRow(0);
            String[] cols = {"Title", "Subtitle", "Authors", "ISBN-13", "Dewey", "Total Copies", "Available"};
            for (int i = 0; i < cols.length; i++) {
                header.createCell(i).setCellValue(cols[i]);
            }
            int r = 1;
            for (BookTitle bt : titles) {
                Row row = sheet.createRow(r++);
                List<BookEdition> editions = editionRepository.findByTitleIdOrderByPublicationYearDesc(bt.getId());
                String isbn13 = editions.isEmpty() ? "" : Objects.toString(editions.get(0).getIsbn13(), "");
                String authors = bt.getAuthors().stream().map(Author::getName).reduce((a, b) -> a + "; " + b).orElse("");
                row.createCell(0).setCellValue(bt.getTitle());
                row.createCell(1).setCellValue(Objects.toString(bt.getSubtitle(), ""));
                row.createCell(2).setCellValue(authors);
                row.createCell(3).setCellValue(isbn13);
                row.createCell(4).setCellValue(Objects.toString(bt.getDeweyCode(), ""));
                row.createCell(5).setCellValue(copyRepository.countTotalByTitle(bt.getId()));
                row.createCell(6).setCellValue(copyRepository.countAvailableByTitleAndBranch(bt.getId(), null));
            }
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to export Excel", e);
        }
    }

    public String exportMarc21Mnemonic(UUID institutionId) {
        List<BookTitle> titles = titleRepository.searchCatalog(institutionId, null, null, null, null, null, null, false,
                org.springframework.data.domain.PageRequest.of(0, 1000)).getContent();
        StringBuilder sb = new StringBuilder();
        for (BookTitle bt : titles) {
            List<BookEdition> editions = editionRepository.findByTitleIdOrderByPublicationYearDesc(bt.getId());
            sb.append("=LDR  00000nam a2200000Ia 4500\n");
            sb.append("=001  ").append(bt.getId()).append("\n");
            if (!editions.isEmpty() && editions.get(0).getIsbn13() != null) {
                sb.append("=020  \\\\$a").append(editions.get(0).getIsbn13()).append("\n");
            }
            if (bt.getDeweyCode() != null) {
                sb.append("=082  04$a").append(bt.getDeweyCode()).append("\n");
            }
            if (!bt.getAuthors().isEmpty()) {
                sb.append("=100  1\\$a").append(bt.getAuthors().get(0).getName()).append("\n");
            }
            sb.append("=245  10$a").append(bt.getTitle());
            if (bt.getSubtitle() != null) sb.append(" :$b").append(bt.getSubtitle());
            sb.append("\n");
            if (bt.getSubject() != null) {
                sb.append("=650  \\0$a").append(bt.getSubject()).append("\n");
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    public IsbnLookupResponse lookupExternalIsbn(String isbn) {
        String cleanIsbn = isbn.replaceAll("[^0-9Xx]", "");
        // Check local catalog first
        var local = editionRepository.findFirstByIsbn13(cleanIsbn).or(() -> editionRepository.findFirstByIsbn10(cleanIsbn));
        if (local.isPresent()) {
            BookEdition be = local.get();
            BookTitle bt = titleRepository.findById(be.getTitleId()).orElse(null);
            if (bt != null) {
                return new IsbnLookupResponse(cleanIsbn, bt.getTitle(),
                        bt.getAuthors().stream().map(Author::getName).toList(),
                        null, be.getPublicationYear(), be.getPages(), "LOCAL_CATALOG", true);
            }
        }
        // Fallback to OpenLibrary API with strict 3s timeout
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://openlibrary.org/api/books?bibkeys=ISBN:" + cleanIsbn + "&format=json&jscmd=data"))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                JsonNode root = objectMapper.readTree(response.body());
                JsonNode bookNode = root.get("ISBN:" + cleanIsbn);
                if (bookNode != null && !bookNode.isMissingNode()) {
                    String title = bookNode.path("title").asText("");
                    List<String> authors = new ArrayList<>();
                    bookNode.path("authors").forEach(a -> authors.add(a.path("name").asText()));
                    String pub = bookNode.path("publishers").isArray() && bookNode.path("publishers").size() > 0
                            ? bookNode.path("publishers").get(0).path("name").asText(null) : null;
                    Integer pages = bookNode.has("number_of_pages") ? bookNode.get("number_of_pages").asInt() : null;
                    return new IsbnLookupResponse(cleanIsbn, title, authors, pub, null, pages, "OPEN_LIBRARY", true);
                }
            }
        } catch (Exception ignored) {
            // Graceful offline/outage fallback
        }
        return new IsbnLookupResponse(cleanIsbn, null, List.of(), null, null, null, "UNAVAILABLE_OR_NOT_FOUND", false);
    }

    private List<ImportRowPreview> parseRows(MultipartFile file) {
        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase() : "";
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        List<ImportRowPreview> previews = new ArrayList<>();

        try {
            if (filename.endsWith(".xlsx")) {
                try (Workbook wb = new XSSFWorkbook(file.getInputStream())) {
                    Sheet sheet = wb.getSheetAt(0);
                    Row header = sheet.getRow(0);
                    Map<String, Integer> idx = new HashMap<>();
                    for (int c = 0; c < header.getLastCellNum(); c++) {
                        idx.put(header.getCell(c).getStringCellValue().trim().toLowerCase(), c);
                    }
                    DataFormatter fmt = new DataFormatter();
                    for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                        Row row = sheet.getRow(r);
                        if (row == null) continue;
                        Map<String, String> map = new HashMap<>();
                        idx.forEach((k, col) -> map.put(k, fmt.formatCellValue(row.getCell(col))));
                        previews.add(validateRow(r + 1, map, actor.getInstitutionId()));
                    }
                }
            } else {
                try (CSVReaderHeaderAware reader = new CSVReaderHeaderAware(
                        new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
                    Map<String, String> raw;
                    int rowNum = 1;
                    while ((raw = reader.readMap()) != null) {
                        rowNum++;
                        Map<String, String> lower = new HashMap<>();
                        raw.forEach((k, v) -> lower.put(k.trim().toLowerCase(), v != null ? v.trim() : ""));
                        previews.add(validateRow(rowNum, lower, actor.getInstitutionId()));
                    }
                }
            }
        } catch (Exception e) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "IMPORT_PARSE_ERROR", "Unable to parse import file: " + e.getMessage());
        }
        return previews;
    }

    private ImportRowPreview validateRow(int rowNum, Map<String, String> map, UUID institutionId) {
        String title = map.getOrDefault("title", "").trim();
        String authors = map.getOrDefault("authors", "").trim();
        String isbn13 = map.getOrDefault("isbn13", "").replaceAll("[^0-9Xx]", "");
        String publisher = map.getOrDefault("publisher", "").trim();
        String cat = map.getOrDefault("category_code", "").trim();
        String acc = map.getOrDefault("accession_number", "").trim();

        Integer pubYear = null;
        String yearStr = map.getOrDefault("publication_year", "").trim();
        if (!yearStr.isBlank()) {
            try { pubYear = Integer.parseInt(yearStr); } catch (NumberFormatException ignored) {}
        }

        int copies = 1;
        String copiesStr = map.getOrDefault("copies", "1").trim();
        if (!copiesStr.isBlank()) {
            try { copies = Math.max(1, Integer.parseInt(copiesStr)); } catch (NumberFormatException ignored) {}
        }

        boolean dupIsbn = !isbn13.isBlank() && editionRepository.findFirstByIsbn13(isbn13).isPresent();
        String error = null;
        if (title.isBlank()) {
            error = "Title is required";
        } else if (!acc.isBlank() && copyRepository.existsByInstitutionIdAndAccessionNumber(institutionId, acc.toUpperCase())) {
            error = "Duplicate accession number: " + acc;
        }
        return new ImportRowPreview(rowNum, title, authors, isbn13, publisher, pubYear, cat, acc, copies, error == null, dupIsbn, error);
    }
}
