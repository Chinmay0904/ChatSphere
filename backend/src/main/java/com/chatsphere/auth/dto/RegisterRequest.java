package com.chatsphere.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Registration payload. Confirmation of the password is a client-side concern; the server
 * receives one password only so a mismatch can never be partially persisted.
 */
public record RegisterRequest(
        @NotBlank(message = "Display name is required.")
        @Size(min = 2, max = 80, message = "Display name must be 2 to 80 characters.")
        String displayName,

        @NotBlank(message = "Username is required.")
        @Size(min = 3, max = 24, message = "Username must be 3 to 24 characters.")
        @Pattern(regexp = "^[a-zA-Z0-9_]+$",
                message = "Use letters, numbers and underscores only.")
        String username,

        @NotBlank(message = "Email is required.")
        @Email(message = "Enter a valid email address.")
        @Size(max = 255, message = "Email is too long.")
        String email,

        @NotBlank(message = "Password is required.")
        @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters.")
        @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
                message = "Include upper and lower case letters and a number.")
        String password
) {
}
