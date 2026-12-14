package com.libraryos.digital.controller;

import com.libraryos.digital.domain.DigitalResource;
import com.libraryos.digital.domain.ResourceAccessLog;
import com.libraryos.digital.repository.ResourceAccessLogRepository;
import com.libraryos.digital.service.DigitalResourceService;
import com.libraryos.digital.service.DigitalResourceService.SignedAccessDto;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/digital-resources")
public class DigitalResourceController {

    private final DigitalResourceService service;
    private final ResourceAccessLogRepository accessLogRepository;

    public DigitalResourceController(DigitalResourceService service, ResourceAccessLogRepository accessLogRepository) {
        this.service = service;
        this.accessLogRepository = accessLogRepository;
    }

    @GetMapping("/public")
    public Page<DigitalResource> listPublic(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return service.listAuthorized(PageRequest.of(page, Math.min(size, 100)));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('DIGITAL_READ')")
    public Page<DigitalResource> listAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return service.listAuthorized(PageRequest.of(page, Math.min(size, 100)));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('DIGITAL_WRITE')")
    public DigitalResource upload(
            @RequestPart("file") MultipartFile file,
            @RequestParam String title,
            @RequestParam(required = false) String description,
            @RequestParam(defaultValue = "PDF") String resourceType,
            @RequestParam(defaultValue = "MEMBER") String accessLevel,
            @RequestParam(required = false) UUID titleId,
            @RequestParam(required = false) String licenseInfo,
            @RequestParam(required = false) String copyrightHolder,
            @RequestParam(required = false) Instant expiresAt
    ) {
        return service.uploadResource(file, title, description, resourceType, accessLevel, titleId, licenseInfo, copyrightHolder, expiresAt);
    }

    @GetMapping("/{id}/access")
    public SignedAccessDto getAccessUrl(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "DOWNLOAD") String action,
            HttpServletRequest req
    ) {
        return service.generateSignedAccessUrl(id, action, req.getRemoteAddr());
    }

    @GetMapping("/{id}/logs")
    @PreAuthorize("hasAuthority('DIGITAL_WRITE')")
    public List<ResourceAccessLog> accessLogs(@PathVariable UUID id) {
        return accessLogRepository.findByResourceIdOrderByAccessedAtDesc(id);
    }
}
