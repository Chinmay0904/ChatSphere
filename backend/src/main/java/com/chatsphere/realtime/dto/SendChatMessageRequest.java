package com.chatsphere.realtime.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record SendChatMessageRequest(
        @NotNull(message = "conversationId is required.")
        UUID conversationId,

        @NotNull(message = "clientMessageId is required.")
        UUID clientMessageId,

        String type,

        @NotBlank(message = "Message cannot be empty.")
        @Size(max = 4000, message = "Messages are limited to 4000 characters.")
        String content
) {
}
