package com.libraryos.seating.realtime;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class SeatingRealtimePublisher {

    private final SimpMessagingTemplate messagingTemplate;
    private final ConcurrentHashMap<UUID, AtomicLong> branchVersions = new ConcurrentHashMap<>();

    public SeatingRealtimePublisher(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    /**
     * Publishes privacy-safe branch-scoped seating events (no PII such as phone, email, or financials).
     */
    public void publishBranchEvent(UUID branchId, String eventType, UUID seatId, UUID readingRoomId, String statusHint) {
        long eventVersion = branchVersions.computeIfAbsent(branchId, k -> new AtomicLong(0)).incrementAndGet();
        Map<String, Object> payload = Map.of(
                "eventType", eventType,
                "branchId", branchId.toString(),
                "seatId", seatId != null ? seatId.toString() : "",
                "readingRoomId", readingRoomId != null ? readingRoomId.toString() : "",
                "statusHint", statusHint != null ? statusHint : "",
                "eventVersion", eventVersion,
                "occurredAt", Instant.now().toString()
        );
        messagingTemplate.convertAndSend("/topic/branches/" + branchId + "/seating", payload);
    }

    public long currentBranchVersion(UUID branchId) {
        return branchVersions.getOrDefault(branchId, new AtomicLong(0)).get();
    }
}
