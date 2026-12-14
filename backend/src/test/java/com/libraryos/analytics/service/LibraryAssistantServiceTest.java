package com.libraryos.analytics.service;

import com.libraryos.catalog.service.CatalogService;
import com.libraryos.catalog.service.CatalogService.BookSummaryDto;
import com.libraryos.shared.config.LibraryOsProperties;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LibraryAssistantServiceTest {

    @Test
    void groundsAnswersStrictlyInCatalogMatchesAndFallsBackWhenDisabled() {
        CatalogService catalogService = mock(CatalogService.class);
        AnalyticsService analyticsService = mock(AnalyticsService.class);
        LibraryOsProperties props = new LibraryOsProperties(null, null, null,
                new LibraryOsProperties.Features(false, false, false, false), null);

        BookSummaryDto match = new BookSummaryDto(
                UUID.randomUUID(), "Designing Data-Intensive Applications", null, "005.74",
                "Distributed Systems", "BOOK", null, List.of("Martin Kleppmann"), "9781449373320", 2017, "English", 2, 1);

        when(catalogService.searchCatalog(eq("distributed systems"), isNull(), isNull(), isNull(), isNull(), isNull(), eq(false), eq(PageRequest.of(0, 5))))
                .thenReturn(new PageImpl<>(List.of(match)));

        LibraryAssistantService assistant = new LibraryAssistantService(catalogService, analyticsService, props);
        var res = assistant.queryCatalogAssistant("Find available books on distributed systems");

        assertThat(res.aiEnabled()).isFalse();
        assertThat(res.mode()).isEqualTo("DETERMINISTIC_FALLBACK");
        assertThat(res.answer()).contains("Designing Data-Intensive Applications").contains("1/2 copies available");
        assertThat(res.groundedMatches()).hasSize(1);
    }
}
