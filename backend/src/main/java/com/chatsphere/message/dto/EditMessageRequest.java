package com.chatsphere.message.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record EditMessageRequest(
        @NotBlank(message = "Message cannot be empty.")
        @Size(max = 4000, message = "Messages are limited to 4000 characters.")
        String content
) {
}