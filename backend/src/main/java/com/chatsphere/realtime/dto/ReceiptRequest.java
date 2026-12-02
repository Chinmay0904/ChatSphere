package com.chatsphere.realtime.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

public record ReceiptRequest(
        @NotNull(message = "conversationId is required.")
        UUID conversationId,

        @Positive(message = "upToSequence must be positive.")
        long upToSequence
) {
}
