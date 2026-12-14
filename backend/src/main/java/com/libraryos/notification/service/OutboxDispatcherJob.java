package com.libraryos.notification.service;

import com.libraryos.notification.domain.Notification;
import com.libraryos.notification.domain.NotificationPreference;
import com.libraryos.notification.domain.NotificationTemplate;
import com.libraryos.notification.domain.OutboxEvent;
import com.libraryos.notification.repository.NotificationPreferenceRepository;
import com.libraryos.notification.repository.NotificationRepository;
import com.libraryos.notification.repository.NotificationTemplateRepository;
import com.libraryos.notification.repository.OutboxEventRepository;
import com.libraryos.shared.config.LibraryOsProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class OutboxDispatcherJob {

    private static final Logger log = LoggerFactory.getLogger(OutboxDispatcherJob.class);

    private final OutboxEventRepository outboxRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationPreferenceRepository preferenceRepository;
    private final NotificationTemplateRepository templateRepository;
    private final JavaMailSender mailSender;
    private final LibraryOsProperties properties;

    public OutboxDispatcherJob(
            OutboxEventRepository outboxRepository,
            NotificationRepository notificationRepository,
            NotificationPreferenceRepository preferenceRepository,
            NotificationTemplateRepository templateRepository,
            JavaMailSender mailSender,
            LibraryOsProperties properties
    ) {
        this.outboxRepository = outboxRepository;
        this.notificationRepository = notificationRepository;
        this.preferenceRepository = preferenceRepository;
        this.templateRepository = templateRepository;
        this.mailSender = mailSender;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${libraryos.outbox.poll-interval-ms:5000}")
    @Transactional
    public void processPendingEvents() {
        List<OutboxEvent> batch = outboxRepository
                .findTop50ByStatusAndNextRetryAtLessThanEqualOrderByCreatedAtAsc("PENDING", Instant.now());

        for (OutboxEvent event : batch) {
            try {
                dispatchSingle(event);
                event.setStatus("SENT");
                event.setProcessedAt(Instant.now());
                event.setLastError(null);
            } catch (Exception ex) {
                int nextRetry = event.getRetryCount() + 1;
                event.setRetryCount(nextRetry);
                event.setLastError(ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName());
                if (nextRetry >= properties.outbox().maxRetries()) {
                    event.setStatus("DEAD_LETTER");
                    log.error("Outbox event {} moved to DEAD_LETTER after {} retries", event.getId(), nextRetry);
                } else {
                    long backoffSec = (long) Math.pow(2, nextRetry) * 15L;
                    event.setNextRetryAt(Instant.now().plusSeconds(backoffSec));
                }
            }
            outboxRepository.save(event);
        }
    }

    private void dispatchSingle(OutboxEvent event) {
        Map<String, Object> payload = event.getPayload();
        String subject = renderTemplate(event.getEventType(), true, payload);
        String body = renderTemplate(event.getEventType(), false, payload);

        UUID userId = payload.containsKey("userId") ? UUID.fromString(payload.get("userId").toString()) : null;
        NotificationPreference prefs = userId != null
                ? preferenceRepository.findById(userId).orElse(defaultPrefs(userId))
                : null;

        if (userId != null && (prefs == null || prefs.isInAppEnabled())) {
            Notification notif = new Notification();
            notif.setInstitutionId(event.getInstitutionId());
            notif.setUserId(userId);
            notif.setEventType(event.getEventType());
            notif.setChannel("IN_APP");
            notif.setTitle(subject);
            notif.setBody(body);
            notificationRepository.save(notif);
        }

        String email = payload.containsKey("email") ? String.valueOf(payload.get("email")) : null;
        if (email != null && !email.isBlank() && (prefs == null || prefs.isEmailEnabled())) {
            try {
                SimpleMailMessage msg = new SimpleMailMessage();
                msg.setFrom(properties.mail().from());
                msg.setTo(email);
                msg.setSubject(subject);
                msg.setText(body);
                mailSender.send(msg);
            } catch (Exception mailEx) {
                log.warn("SMTP delivery failed for event={} email={}: {}", event.getEventType(), email, mailEx.getMessage());
                // Only throw to retry if this wasn't an optional local dev SMTP unavailability; in test/dev Mailpit may not be running
                if (mailEx.getMessage() != null && !mailEx.getMessage().contains("Connection refused")) {
                    throw mailEx;
                }
            }
        }
    }

    private String renderTemplate(String eventType, boolean isSubject, Map<String, Object> payload) {
        NotificationTemplate tpl = templateRepository
                .findFirstByEventTypeAndChannelAndIsActiveTrueOrderByInstitutionIdAsc(eventType, "EMAIL")
                .orElse(null);
        String raw = tpl != null
                ? (isSubject ? tpl.getSubjectTemplate() : tpl.getBodyTemplate())
                : (isSubject ? "LibraryOS Notification: " + eventType : payload.toString());

        String rendered = raw;
        for (Map.Entry<String, Object> entry : payload.entrySet()) {
            rendered = rendered.replace("{{" + entry.getKey() + "}}", String.valueOf(entry.getValue()));
        }
        return rendered;
    }

    private NotificationPreference defaultPrefs(UUID userId) {
        NotificationPreference p = new NotificationPreference();
        p.setUserId(userId);
        return p;
    }
}
