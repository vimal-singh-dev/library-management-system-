package com.libraryos.notification.repository;

import com.libraryos.notification.domain.NotificationTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationTemplateRepository extends JpaRepository<NotificationTemplate, UUID> {
    Optional<NotificationTemplate> findFirstByEventTypeAndChannelAndIsActiveTrueOrderByInstitutionIdAsc(String eventType, String channel);
    List<NotificationTemplate> findAllByOrderByEventTypeAsc();
}
