package com.chatsphere.reply.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ReplyRequest(
    @NotNull UUID messageId,
    @NotNull UUID originalMessageId,
    @NotBlank String content
) {}