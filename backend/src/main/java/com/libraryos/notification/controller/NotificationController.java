package com.libraryos.notification.controller;

import com.libraryos.iam.repository.UserRepository;
import com.libraryos.notification.domain.Notification;
import com.libraryos.notification.domain.NotificationPreference;
import com.libraryos.notification.domain.NotificationTemplate;
import com.libraryos.notification.domain.OutboxEvent;
import com.libraryos.notification.repository.NotificationPreferenceRepository;
import com.libraryos.notification.repository.NotificationRepository;
import com.libraryos.notification.repository.NotificationTemplateRepository;
import com.libraryos.notification.repository.OutboxEventRepository;
import com.libraryos.shared.audit.AuditService;
import com.libraryos.shared.exception.ForbiddenOperationException;
import com.libraryos.shared.exception.ResourceNotFoundException;
import com.libraryos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationRepository notificationRepository;
    private final NotificationPreferenceRepository preferenceRepository;
    private final NotificationTemplateRepository templateRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public NotificationController(
            NotificationRepository notificationRepository,
            NotificationPreferenceRepository preferenceRepository,
            NotificationTemplateRepository templateRepository,
            OutboxEventRepository outboxEventRepository,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.notificationRepository = notificationRepository;
        this.preferenceRepository = preferenceRepository;
        this.templateRepository = templateRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    public record PreferenceUpdateRequest(boolean emailEnabled, boolean inAppEnabled, boolean smsEnabled, int dueReminderDaysBefore) {}
    public record AnnouncementRequest(@NotBlank String title, @NotBlank String body) {}
    public record TemplateUpdateRequest(@NotBlank String subjectTemplate, @NotBlank String bodyTemplate, boolean isActive) {}

    @GetMapping
    public Page<Notification> myNotifications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        var principal = SecurityUtils.requirePrincipal();
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(
                principal.getUserId(), PageRequest.of(page, Math.min(size, 100)));
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount() {
        var principal = SecurityUtils.requirePrincipal();
        return Map.of("unreadCount", notificationRepository.countByUserIdAndIsReadFalse(principal.getUserId()));
    }

    @PatchMapping("/{id}/read")
    @Transactional
    public Notification markRead(@PathVariable UUID id) {
        var principal = SecurityUtils.requirePrincipal();
        Notification n = notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        if (!n.getUserId().equals(principal.getUserId())) {
            throw new ForbiddenOperationException("Cannot access another user's notification.");
        }
        n.setRead(true);
        n.setReadAt(Instant.now());
        return notificationRepository.save(n);
    }

    @PostMapping("/read-all")
    @Transactional
    public Map<String, Integer> markAllRead() {
        var principal = SecurityUtils.requirePrincipal();
        List<Notification> unread = notificationRepository.findByUserIdAndIsReadFalse(principal.getUserId());
        Instant now = Instant.now();
        unread.forEach(n -> {
            n.setRead(true);
            n.setReadAt(now);
        });
        notificationRepository.saveAll(unread);
        return Map.of("updated", unread.size());
    }

    @GetMapping("/preferences")
    public NotificationPreference getPreferences() {
        var principal = SecurityUtils.requirePrincipal();
        return preferenceRepository.findById(principal.getUserId()).orElseGet(() -> {
            NotificationPreference p = new NotificationPreference();
            p.setUserId(principal.getUserId());
            return p;
        });
    }

    @PutMapping("/preferences")
    @Transactional
    public NotificationPreference updatePreferences(@RequestBody PreferenceUpdateRequest req) {
        var principal = SecurityUtils.requirePrincipal();
        NotificationPreference p = preferenceRepository.findById(principal.getUserId()).orElseGet(() -> {
            NotificationPreference np = new NotificationPreference();
            np.setUserId(principal.getUserId());
            return np;
        });
        p.setEmailEnabled(req.emailEnabled());
        p.setInAppEnabled(req.inAppEnabled());
        p.setSmsEnabled(req.smsEnabled());
        p.setDueReminderDaysBefore(Math.max(1, Math.min(req.dueReminderDaysBefore(), 14)));
        p.setUpdatedAt(Instant.now());
        return preferenceRepository.save(p);
    }

    @PostMapping("/announcements")
    @PreAuthorize("hasAuthority('NOTIFICATION_MANAGE')")
    @Transactional
    public Map<String, Object> broadcastAnnouncement(@Valid @RequestBody AnnouncementRequest req) {
        var principal = SecurityUtils.requirePrincipal();
        var users = userRepository.findByInstitutionIdOrderByCreatedAtDesc(principal.getInstitutionId(), PageRequest.of(0, 1000)).getContent();
        List<Notification> notifications = users.stream().map(u -> {
            Notification n = new Notification();
            n.setInstitutionId(principal.getInstitutionId());
            n.setUserId(u.getId());
            n.setEventType("LIBRARY_ANNOUNCEMENT");
            n.setChannel("IN_APP");
            n.setTitle(req.title().trim());
            n.setBody(req.body().trim());
            return n;
        }).toList();
        notificationRepository.saveAll(notifications);
        auditService.log("ANNOUNCEMENT_BROADCAST", "NOTIFICATION", "ALL", Map.of("recipients", notifications.size()));
        return Map.of("sentCount", notifications.size());
    }

    @GetMapping("/templates")
    @PreAuthorize("hasAuthority('NOTIFICATION_MANAGE')")
    public List<NotificationTemplate> listTemplates() {
        return templateRepository.findAllByOrderByEventTypeAsc();
    }

    @PutMapping("/templates/{id}")
    @PreAuthorize("hasAuthority('NOTIFICATION_MANAGE')")
    @Transactional
    public NotificationTemplate updateTemplate(@PathVariable UUID id, @Valid @RequestBody TemplateUpdateRequest req) {
        NotificationTemplate tpl = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Template not found"));
        tpl.setSubjectTemplate(req.subjectTemplate());
        tpl.setBodyTemplate(req.bodyTemplate());
        tpl.setActive(req.isActive());
        tpl.setUpdatedAt(Instant.now());
        return templateRepository.save(tpl);
    }

    @GetMapping("/delivery-logs")
    @PreAuthorize("hasAuthority('NOTIFICATION_MANAGE')")
    public Page<OutboxEvent> deliveryLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        var principal = SecurityUtils.requirePrincipal();
        return outboxEventRepository.findByInstitutionIdOrderByCreatedAtDesc(
                principal.getInstitutionId(), PageRequest.of(page, Math.min(size, 100)));
    }
}
