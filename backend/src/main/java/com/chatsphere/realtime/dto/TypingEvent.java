package com.chatsphere.realtime.dto;

import java.time.Instant;
import java.util.UUID;

/** Ephemeral typing state; never written to PostgreSQL. */
public record TypingEvent(
        UUID conversationId,
        UUID userId,
        String username,
        String displayName,
        boolean typing,
        Instant expiresAt
) {
}
