package com.chatsphere.report.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ReportRequest(
    @NotNull UUID messageId,
    @NotBlank String reason
) {}