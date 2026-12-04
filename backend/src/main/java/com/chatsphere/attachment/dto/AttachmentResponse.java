package com.chatsphere.attachment.dto;

import java.time.Instant;
import java.util.UUID;

import com.chatsphere.attachment.entity.Attachment;

public record AttachmentResponse(
    UUID id,
    UUID messageId,
    String originalFilename,
    String mimeType,
    long sizeBytes,
    String downloadUrl,
    Long durationMs,
    Instant createdAt,
    UUID createdBy
) {
    public static AttachmentResponse from(Attachment a) {
        return new AttachmentResponse(
            a.getId(),
            a.getMessage().getId(),
            a.getOriginalFilename(),
            a.getMimeType(),
            a.getSizeBytes(),
            "/api/v1/attachments/download/" + a.getStorageKey(),
            a.getDurationMs(),
            a.getCreatedAt(),
            a.getCreatedBy()
        );
    }
}
