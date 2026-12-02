package com.chatsphere.realtime.dto;

import java.time.Instant;
import java.util.UUID;

public record PresenceEvent(
        UUID userId,
        String status,
        Instant lastSeenAt,
        int sessionCount
) {
}
