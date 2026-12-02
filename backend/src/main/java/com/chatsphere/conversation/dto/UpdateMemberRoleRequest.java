package com.chatsphere.conversation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record UpdateMemberRoleRequest(
        @NotBlank(message = "Role is required.")
        @Pattern(regexp = "ADMIN|MEMBER", message = "Role must be ADMIN or MEMBER.")
        String role
) {
}
