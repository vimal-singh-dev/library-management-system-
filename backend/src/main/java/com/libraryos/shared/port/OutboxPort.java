package com.libraryos.shared.port;

import java.util.Map;
import java.util.UUID;

public interface OutboxPort {
    void publish(UUID institutionId, String aggregateType, String aggregateId, String eventType, String dedupKey, Map<String, Object> payload);
}
