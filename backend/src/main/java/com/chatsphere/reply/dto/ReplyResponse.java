package com.chatsphere.reply.dto;

import java.time.Instant;
import java.util.UUID;

import com.chatsphere.reply.entity.ReplyReference;

public record ReplyResponse(
    UUID id,
    UUID messageId,
    UUID originalMessageId,
    String quotedPreview,
    Instant createdAt
) {
    public static ReplyResponse from(ReplyReference r) {
        return new ReplyResponse(
            r.getId(),
            r.getMessage().getId(),
            r.getOriginalMessage().getId(),
            r.getQuotedPreview(),
            r.getCreatedAt()
        );
    }
}