package com.libraryos.inventory.domain;

import com.libraryos.shared.exception.ConflictException;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

@Component
public class CopyStateMachine {

    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = Map.of(
            "AVAILABLE", Set.of("RESERVED", "ISSUED", "IN_TRANSIT", "LOST", "DAMAGED", "UNDER_REPAIR", "WITHDRAWN"),
            "RESERVED", Set.of("ISSUED", "AVAILABLE", "LOST", "DAMAGED", "WITHDRAWN"),
            "ISSUED", Set.of("AVAILABLE", "RESERVED", "LOST", "DAMAGED"),
            "IN_TRANSIT", Set.of("AVAILABLE", "LOST", "DAMAGED"),
            "DAMAGED", Set.of("UNDER_REPAIR", "WITHDRAWN", "LOST"),
            "UNDER_REPAIR", Set.of("AVAILABLE", "DAMAGED", "WITHDRAWN"),
            "LOST", Set.of("AVAILABLE", "DAMAGED", "WITHDRAWN"),
            "WITHDRAWN", Set.of()
    );

    public void validateTransition(String fromStatus, String toStatus) {
        if (fromStatus == null || fromStatus.equals(toStatus)) {
            return;
        }
        Set<String> allowed = ALLOWED_TRANSITIONS.getOrDefault(fromStatus, Set.of());
        if (!allowed.contains(toStatus)) {
            throw new ConflictException("INVALID_COPY_STATE_TRANSITION",
                    "Cannot transition copy from " + fromStatus + " directly to " + toStatus + ".");
        }
    }
}
