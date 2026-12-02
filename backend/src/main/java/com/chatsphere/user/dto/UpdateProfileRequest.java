package com.chatsphere.user.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Fields the account owner may change. Email is intentionally absent: changing it requires a
 * verification flow that is out of scope for Phase 2.
 */
public record UpdateProfileRequest(
        @Size(min = 2, max = 80, message = "Display name must be 2 to 80 characters.")
        String displayName,

        @Size(min = 3, max = 24, message = "Username must be 3 to 24 characters.")
        @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "Use letters, numbers and underscores only.")
        String username,

        @Size(max = 280, message = "Keep your bio under 280 characters.")
        String bio,

        @Size(max = 2048, message = "That image URL is too long.")
        @Pattern(regexp = "^$|^https?://.+", message = "Use an http(s) image URL.")
        String avatarUrl
) {
}
