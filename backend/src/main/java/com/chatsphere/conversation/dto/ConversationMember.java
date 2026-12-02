package com.chatsphere.conversation.dto;

import java.time.Instant;
import java.util.UUID;

public record ConversationMember(
        UUID id,
        String username,
        String displayName,
        String avatarUrl,
        String role,
        Instant joinedAt
) {
}
