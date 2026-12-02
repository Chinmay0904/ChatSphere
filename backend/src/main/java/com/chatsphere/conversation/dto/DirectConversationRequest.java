package com.chatsphere.conversation.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Body for POST /conversations/direct — the other participant's user id. */
public record DirectConversationRequest(
        @NotNull(message = "Choose a user to message.")
        UUID userId
) {
}
