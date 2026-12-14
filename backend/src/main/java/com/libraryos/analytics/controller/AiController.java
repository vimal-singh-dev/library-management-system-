package com.libraryos.analytics.controller;

import com.libraryos.analytics.service.LibraryAssistantService;
import com.libraryos.analytics.service.LibraryAssistantService.AssistantResponse;
import com.libraryos.catalog.service.CatalogService.BookSummaryDto;
import com.libraryos.shared.security.SecurityUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/ai")
public class AiController {

    private final LibraryAssistantService assistantService;

    public AiController(LibraryAssistantService assistantService) {
        this.assistantService = assistantService;
    }

    public record AssistantQueryRequest(String prompt) {}

    @PostMapping("/assistant")
    @PreAuthorize("isAuthenticated()")
    public AssistantResponse askAssistant(@RequestBody AssistantQueryRequest req) {
        return assistantService.queryCatalogAssistant(req.prompt());
    }

    @GetMapping("/recommendations")
    public List<BookSummaryDto> recommendations(@RequestParam(required = false) UUID titleId) {
        return assistantService.recommendForUser(titleId);
    }

    @GetMapping("/acquisition-suggestions")
    @PreAuthorize("hasAuthority('ANALYTICS_READ')")
    public Map<String, List<String>> acquisitionSuggestions() {
        var actor = SecurityUtils.requirePrincipal();
        return Map.of("suggestions", assistantService.suggestAcquisitions(actor.getInstitutionId()));
    }
}
