package com.chatsphere.attachment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AttachmentUploadRequest(
    @NotNull UUID messageId,
    @NotBlank String originalFilename,
    @NotBlank String mimeType
) {}