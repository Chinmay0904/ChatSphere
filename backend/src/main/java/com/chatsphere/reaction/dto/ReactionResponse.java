package com.chatsphere.reaction.dto;

import java.time.Instant;
import java.util.UUID;

import com.chatsphere.reaction.entity.Reaction;

public record ReactionResponse(
    UUID id,
    UUID messageId,
    UUID userId,
    String emoji,
    Instant createdAt
) {
    public static ReactionResponse from(Reaction r) {
        return new ReactionResponse(
            r.getId(),
            r.getMessage().getId(),
            r.getUserId(),
            r.getEmoji(),
            r.getCreatedAt()
        );
    }
}