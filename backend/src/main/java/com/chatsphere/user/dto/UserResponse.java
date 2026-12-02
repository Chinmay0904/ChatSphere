package com.chatsphere.user.dto;

import com.chatsphere.user.entity.User;
import com.chatsphere.user.entity.User.AccountStatus;
import com.chatsphere.user.entity.User.Role;
import com.chatsphere.user.entity.User.Status;
import java.time.Instant;
import java.util.UUID;

/** Full public profile — every user column except password_hash. */
public record UserResponse(
        UUID id,
        String username,
        String email,
        String displayName,
        String avatarUrl,
        String bio,
        Role role,
        Status status,
        AccountStatus accountStatus,
        Instant lastSeenAt,
        Instant createdAt,
        Instant updatedAt
) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getDisplayName(),
                user.getAvatarUrl(),
                user.getBio(),
                user.getRole(),
                user.getStatus(),
                user.getAccountStatus(),
                user.getLastSeenAt(),
                user.getCreatedAt(),
                user.getUpdatedAt());
    }
}
