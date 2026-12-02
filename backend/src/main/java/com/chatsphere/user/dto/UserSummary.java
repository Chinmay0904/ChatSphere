package com.chatsphere.user.dto;

import java.util.UUID;

/** Compact sender/participant projection reused by message and conversation DTOs. */
public record UserSummary(
        UUID id,
        String username,
        String displayName,
        String avatarUrl
) {
}
