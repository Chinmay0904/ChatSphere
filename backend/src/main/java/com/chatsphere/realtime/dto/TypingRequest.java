package com.chatsphere.realtime.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record TypingRequest(
        @NotNull(message = "conversationId is required.")
        UUID conversationId,

        boolean typing
) {
}
