package com.libraryos.analytics.controller;

import com.libraryos.analytics.service.AnalyticsService;
import com.libraryos.analytics.service.AnalyticsService.*;
import com.libraryos.shared.security.SecurityUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/analytics/overview")
    @PreAuthorize("hasAuthority('ANALYTICS_READ')")
    public Map<String, Object> overview() {
        var actor = SecurityUtils.requirePrincipal();
        var instId = actor.getInstitutionId();
        return Map.of(
                "kpis", analyticsService.getOverview(instId),
                "mostBorrowed", analyticsService.getMostBorrowedBooks(instId),
                "popularCategories", analyticsService.getPopularCategories(instId),
                "branchPerformance", analyticsService.getBranchPerformance(instId)
        );
    }

    @GetMapping("/reports/executive.csv")
    @PreAuthorize("hasAuthority('ANALYTICS_READ')")
    public ResponseEntity<byte[]> reportCsv() {
        var actor = SecurityUtils.requirePrincipal();
        byte[] data = analyticsService.exportExecutiveReportCsv(actor.getInstitutionId());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=libraryos-executive-report.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(data);
    }

    @GetMapping("/reports/executive.pdf")
    @PreAuthorize("hasAuthority('ANALYTICS_READ')")
    public ResponseEntity<byte[]> reportPdf() {
        var actor = SecurityUtils.requirePrincipal();
        byte[] data = analyticsService.exportExecutiveReportPdf(actor.getInstitutionId());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=libraryos-executive-report.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(data);
    }
}
