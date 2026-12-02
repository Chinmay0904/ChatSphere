package com.chatsphere.conversation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record CreateGroupRequest(
        @NotBlank(message = "Group name is required.")
        @Size(max = 120, message = "Group names are limited to 120 characters.")
        String title,

        @Size(max = 500, message = "Descriptions are limited to 500 characters.")
        String description,

        String avatarUrl,

        @NotEmpty(message = "Select at least one other member.")
        List<@NotNull UUID> memberIds
) {
}
