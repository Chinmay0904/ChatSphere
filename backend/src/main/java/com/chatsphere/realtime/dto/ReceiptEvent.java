package com.chatsphere.realtime.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * A recipient acknowledged everything up to {@code upToSequence}. Counts describe the newest
 * acknowledged message and support group summaries ("read by 3 of 5").
 */
public record ReceiptEvent(
        UUID conversationId,
        UUID messageId,
        UUID userId,
        long upToSequence,
        String status,
        int deliveredCount,
        int readCount,
        int recipientCount,
        Instant updatedAt
) {
}
