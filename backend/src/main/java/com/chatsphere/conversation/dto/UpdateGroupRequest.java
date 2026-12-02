package com.chatsphere.conversation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateGroupRequest(
        @NotBlank(message = "Group name is required.")
        @Size(max = 120, message = "Group names are limited to 120 characters.")
        String title,

        @Size(max = 500, message = "Descriptions are limited to 500 characters.")
        String description,

        String avatarUrl
) {
}
