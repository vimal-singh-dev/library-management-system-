package com.libraryos.digital.service;

import com.libraryos.catalog.service.CatalogService;
import com.libraryos.digital.domain.DigitalResource;
import com.libraryos.digital.domain.ResourceAccessLog;
import com.libraryos.digital.repository.DigitalResourceRepository;
import com.libraryos.digital.repository.ResourceAccessLogRepository;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.config.LibraryOsProperties;
import com.libraryos.shared.exception.BusinessException;
import com.libraryos.shared.exception.ForbiddenOperationException;
import com.libraryos.shared.exception.ResourceNotFoundException;
import com.libraryos.shared.security.SecurityUtils;
import com.libraryos.shared.security.UserPrincipal;
import com.libraryos.shared.util.HashUtils;
import org.apache.tika.Tika;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.nio.file.Paths;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class DigitalResourceService {

    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "application/pdf",
            "application/epub+zip",
            "text/plain",
            "image/png",
            "image/jpeg"
    );

    private static final long MAX_BYTES = 25L * 1024 * 1024;

    private final DigitalResourceRepository resourceRepository;
    private final ResourceAccessLogRepository accessLogRepository;
    private final CatalogService catalogService;
    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final LibraryOsProperties properties;
    private final AuditService auditService;
    private final Tika tika = new Tika();

    public DigitalResourceService(
            DigitalResourceRepository resourceRepository,
            ResourceAccessLogRepository accessLogRepository,
            CatalogService catalogService,
            S3Client s3Client,
            S3Presigner s3Presigner,
            LibraryOsProperties properties,
            AuditService auditService
    ) {
        this.resourceRepository = resourceRepository;
        this.accessLogRepository = accessLogRepository;
        this.catalogService = catalogService;
        this.s3Client = s3Client;
        this.s3Presigner = s3Presigner;
        this.properties = properties;
        this.auditService = auditService;
    }

    public record SignedAccessDto(UUID resourceId, String title, String mimeType, String signedUrl, Instant urlExpiresAt) {}

    @Transactional(readOnly = true)
    public Page<DigitalResource> listAuthorized(Pageable pageable) {
        UUID instId = catalogService.resolveInstitutionId();
        return SecurityUtils.getCurrentPrincipal()
                .map(p -> resourceRepository.findByInstitutionIdOrderByCreatedAtDesc(instId, pageable))
                .orElseGet(() -> resourceRepository.findByInstitutionIdAndAccessLevelOrderByCreatedAtDesc(instId, "PUBLIC", pageable));
    }

    @Transactional
    public DigitalResource uploadResource(
            MultipartFile file, String title, String description, String resourceType,
            String accessLevel, UUID titleId, String licenseInfo, String copyrightHolder, Instant expiresAt
    ) {
        UserPrincipal actor = SecurityUtils.requirePrincipal();
        if (file.isEmpty() || file.getSize() > MAX_BYTES) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_FILE_SIZE", "File must be non-empty and <= 25MB.");
        }

        byte[] bytes;
        String detectedMime;
        try {
            bytes = file.getBytes();
            detectedMime = tika.detect(bytes);
        } catch (Exception e) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "FILE_READ_ERROR", "Could not read uploaded file.");
        }

        if (!ALLOWED_MIME_TYPES.contains(detectedMime)) {
            throw new BusinessException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_FILE_TYPE",
                    "Detected file content type '" + detectedMime + "' is not permitted.");
        }

        String rawName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "document.bin";
        String safeFilename = Paths.get(rawName).getFileName().toString().replaceAll("[^a-zA-Z0-9._-]", "_");
        String objectKey = "digital/" + actor.getInstitutionId() + "/" + UUID.randomUUID() + "-" + safeFilename;

        ensureBucketExists();
        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket(properties.storage().bucket())
                        .key(objectKey)
                        .contentType(detectedMime)
                        .contentDisposition("attachment; filename=\"" + safeFilename + "\"")
                        .build(),
                RequestBody.fromBytes(bytes)
        );

        DigitalResource dr = new DigitalResource();
        dr.setInstitutionId(actor.getInstitutionId());
        dr.setTitleId(titleId);
        dr.setTitle(title.trim());
        dr.setDescription(description);
        dr.setResourceType(resourceType != null ? resourceType.toUpperCase() : "PDF");
        dr.setObjectKey(objectKey);
        dr.setOriginalFilename(safeFilename);
        dr.setMimeType(detectedMime);
        dr.setFileSizeBytes(bytes.length);
        dr.setChecksumSha256(HashUtils.sha256Hex(bytes));
        dr.setAccessLevel(accessLevel != null ? accessLevel.toUpperCase() : "MEMBER");
        dr.setLicenseInfo(licenseInfo);
        dr.setCopyrightHolder(copyrightHolder);
        dr.setExpiresAt(expiresAt);
        dr.setUploadedBy(actor.getUserId());
        DigitalResource saved = resourceRepository.save(dr);

        auditService.log("DIGITAL_RESOURCE_UPLOADED", "DIGITAL_RESOURCE", saved.getId().toString(),
                Map.of("mime", detectedMime, "size", bytes.length));
        return saved;
    }

    @Transactional
    public SignedAccessDto generateSignedAccessUrl(UUID resourceId, String action, String ip) {
        DigitalResource dr = resourceRepository.findById(resourceId)
                .orElseThrow(() -> new ResourceNotFoundException("Digital resource not found"));

        if (dr.getExpiresAt() != null && dr.getExpiresAt().isBefore(Instant.now())) {
            throw new BusinessException(HttpStatus.GONE, "RESOURCE_EXPIRED", "Access period for this resource has expired.");
        }

        UserPrincipal actor = SecurityUtils.getCurrentPrincipal().orElse(null);
        if (!"PUBLIC".equals(dr.getAccessLevel())) {
            if (actor == null) {
                throw new ForbiddenOperationException("Authentication required to access this resource.");
            }
            SecurityUtils.assertInstitutionAccess(dr.getInstitutionId());
            if ("FACULTY_ONLY".equals(dr.getAccessLevel())
                    && !(actor.hasRole("FACULTY") || actor.hasRole("LIBRARIAN") || actor.hasRole("LIBRARY_ADMIN") || actor.hasRole("SUPER_ADMIN"))) {
                throw new ForbiddenOperationException("This resource is restricted to Faculty and Library Staff.");
            }
        }

        GetObjectRequest getReq = GetObjectRequest.builder()
                .bucket(properties.storage().bucket())
                .key(dr.getObjectKey())
                .build();
        GetObjectPresignRequest presignReq = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(5))
                .getObjectRequest(getReq)
                .build();
        String signedUrl = s3Presigner.presignGetObject(presignReq).url().toString();

        ResourceAccessLog accessLog = new ResourceAccessLog();
        accessLog.setResourceId(resourceId);
        accessLog.setUserId(actor != null ? actor.getUserId() : null);
        accessLog.setAction(action);
        accessLog.setIpAddress(ip);
        accessLogRepository.save(accessLog);

        return new SignedAccessDto(resourceId, dr.getTitle(), dr.getMimeType(), signedUrl, Instant.now().plusSeconds(300));
    }

    private void ensureBucketExists() {
        String bucket = properties.storage().bucket();
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(bucket).build());
        } catch (Exception e) {
            s3Client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
        }
    }
}
