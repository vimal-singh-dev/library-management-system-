package com.libraryos.notification.service;

import com.libraryos.notification.domain.OutboxEvent;
import com.libraryos.notification.repository.OutboxEventRepository;
import com.libraryos.shared.port.OutboxPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

@Service
public class OutboxPublisherImpl implements OutboxPort {

    private final OutboxEventRepository outboxRepository;

    public OutboxPublisherImpl(OutboxEventRepository outboxRepository) {
        this.outboxRepository = outboxRepository;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(UUID institutionId, String aggregateType, String aggregateId,
                        String eventType, String dedupKey, Map<String, Object> payload) {
        if (outboxRepository.existsByDedupKey(dedupKey)) {
            return;
        }
        OutboxEvent event = new OutboxEvent();
        event.setInstitutionId(institutionId);
        event.setAggregateType(aggregateType);
        event.setAggregateId(aggregateId);
        event.setEventType(eventType);
        event.setDedupKey(dedupKey);
        event.setPayload(payload == null ? Map.of() : payload);
        outboxRepository.save(event);
    }
}
