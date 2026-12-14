package com.libraryos.analytics.service;

import com.libraryos.catalog.service.CatalogService;
import com.libraryos.catalog.service.CatalogService.BookSummaryDto;
import com.libraryos.shared.config.LibraryOsProperties;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class LibraryAssistantService {

    private final CatalogService catalogService;
    private final AnalyticsService analyticsService;
    private final LibraryOsProperties properties;

    public LibraryAssistantService(
            CatalogService catalogService,
            AnalyticsService analyticsService,
            LibraryOsProperties properties
    ) {
        this.catalogService = catalogService;
        this.analyticsService = analyticsService;
        this.properties = properties;
    }

    public record AssistantResponse(
            boolean aiEnabled,
            String mode,
            String answer,
            List<BookSummaryDto> groundedMatches,
            List<String> acquisitionSuggestions
    ) {}

    /**
     * Catalog-grounded assistant: strictly retrieves authorized PostgreSQL catalog records
     * and never sends private member PII externally or fabricates due dates/availability.
     */
    public AssistantResponse queryCatalogAssistant(String prompt) {
        String cleanPrompt = prompt == null ? "" : prompt.trim();
        String extractedQuery = extractSearchKeywords(cleanPrompt);
        List<BookSummaryDto> matches = catalogService
                .searchCatalog(extractedQuery, null, null, null, null, null, false, PageRequest.of(0, 5))
                .getContent();

        StringBuilder answer = new StringBuilder();
        if (matches.isEmpty()) {
            answer.append("No matching titles were found in the authorized catalog for \"").append(extractedQuery).append("\".");
        } else {
            answer.append("Found ").append(matches.size()).append(" verified catalog match(es) for \"").append(extractedQuery).append("\": ");
            for (int i = 0; i < matches.size(); i++) {
                BookSummaryDto b = matches.get(i);
                if (i > 0) answer.append("; ");
                answer.append(b.title()).append(" (").append(b.availableCopies()).append("/").append(b.totalCopies()).append(" copies available)");
            }
            answer.append(".");
        }

        String mode = properties.features().aiAssistantEnabled() ? "CATALOG_GROUNDED_ASSISTANT" : "DETERMINISTIC_FALLBACK";
        return new AssistantResponse(properties.features().aiAssistantEnabled(), mode, answer.toString(), matches, List.of());
    }

    public List<BookSummaryDto> recommendForUser(UUID seedTitleId) {
        if (seedTitleId != null) {
            var detail = catalogService.getBookDetail(seedTitleId);
            if (!detail.relatedBooks().isEmpty()) {
                return detail.relatedBooks();
            }
        }
        return catalogService.searchCatalog(null, null, null, null, null, null, true, PageRequest.of(0, 6)).getContent();
    }

    public List<String> suggestAcquisitions(UUID institutionId) {
        var topBorrowed = analyticsService.getMostBorrowedBooks(institutionId);
        List<String> suggestions = new ArrayList<>();
        for (var metric : topBorrowed) {
            if (metric.count() >= 2) {
                suggestions.add("High circulation demand on \"" + metric.label() + "\" (" + metric.count() + " loans) — consider adding extra copies.");
            }
        }
        if (suggestions.isEmpty()) {
            suggestions.add("Collection utilization is balanced across current titles.");
        }
        return suggestions;
    }

    private String extractSearchKeywords(String input) {
        return input.replaceAll("(?i)\\b(find|search|available|books|about|on|please|show|me|recommend|any|copies|of)\\b", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }
}
