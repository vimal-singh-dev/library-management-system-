package com.libraryos.catalog.service;

import com.libraryos.digital.domain.DigitalResource;
import com.libraryos.digital.repository.DigitalResourceRepository;
import com.libraryos.digital.repository.ResourceAccessLogRepository;
import com.libraryos.digital.service.DigitalResourceService;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.config.LibraryOsProperties;
import com.libraryos.shared.exception.BusinessException;
import com.libraryos.shared.exception.ForbiddenOperationException;
import com.libraryos.shared.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BarcodeAndDigitalSecurityTest {

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void generatesBarcodeQrAndPrintablePdfLabels() {
        BarcodeQrService svc = new BarcodeQrService();
        byte[] barcode = svc.generateBarcodePng("ACC-2026-0001", 200, 60);
        byte[] qr = svc.generateQrPng("LIBQR-STU-2026-101", 180);
        byte[] pdf = svc.generatePrintableLabelsPdf(List.of(
                new BarcodeQrService.LabelItem("Designing Data-Intensive Applications", "ACC-2026-0001", "ACC-2026-0001", "005.74")
        ));

        assertThat(barcode).hasSizeGreaterThan(100);
        assertThat(qr).hasSizeGreaterThan(100);
        assertThat(new String(pdf, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");
    }

    @Test
    void blocksMaliciousHtmlScriptUploadMasqueradingAsPdf() {
        UUID instId = UUID.randomUUID();
        UserPrincipal librarian = new UserPrincipal(UUID.randomUUID(), instId, UUID.randomUUID(),
                "lib@libraryos.local", "Lib", "h", true, 0, Set.of("LIBRARIAN"), Set.of("DIGITAL_WRITE"));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(librarian, null, librarian.getAuthorities()));

        LibraryOsProperties props = new LibraryOsProperties(null,
                new LibraryOsProperties.Storage("http://localhost:9000", "http://localhost:9000", "k", "s", "b", "ap-south-1"),
                null, null, null);
        DigitalResourceService digital = new DigitalResourceService(
                mock(DigitalResourceRepository.class), mock(ResourceAccessLogRepository.class),
                mock(CatalogService.class), mock(S3Client.class), mock(S3Presigner.class), props, mock(AuditService.class));

        MockMultipartFile maliciousHtml = new MockMultipartFile(
                "file", "evil.pdf", "application/pdf", "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> digital.uploadResource(maliciousHtml, "Evil", null, "PDF", "MEMBER", null, null, null, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("not permitted");
    }

    @Test
    void blocksStudentFromFacultyOnlyDigitalResource() {
        UUID instId = UUID.randomUUID();
        UserPrincipal student = new UserPrincipal(UUID.randomUUID(), instId, UUID.randomUUID(),
                "stu@libraryos.local", "Student", "h", true, 0, Set.of("STUDENT"), Set.of("DIGITAL_READ"));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(student, null, student.getAuthorities()));

        DigitalResourceRepository repo = mock(DigitalResourceRepository.class);
        UUID resId = UUID.randomUUID();
        DigitalResource dr = new DigitalResource();
        dr.setInstitutionId(instId);
        dr.setAccessLevel("FACULTY_ONLY");
        when(repo.findById(resId)).thenReturn(Optional.of(dr));

        DigitalResourceService digital = new DigitalResourceService(
                repo, mock(ResourceAccessLogRepository.class), mock(CatalogService.class),
                mock(S3Client.class), mock(S3Presigner.class), mock(LibraryOsProperties.class), mock(AuditService.class));

        assertThatThrownBy(() -> digital.generateSignedAccessUrl(resId, "DOWNLOAD", "127.0.0.1"))
                .isInstanceOf(ForbiddenOperationException.class);
    }
}
