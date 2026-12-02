package com.chatsphere.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Login payload. {@code identifier} accepts either the email address or the username; the
 * response is identical for an unknown account and a wrong password.
 */
public record LoginRequest(
        @NotBlank(message = "Enter your email or username.")
        @Size(max = 255, message = "That value is too long.")
        String identifier,

        @NotBlank(message = "Enter your password.")
        @Size(max = 72, message = "That password is too long.")
        String password
) {
}
