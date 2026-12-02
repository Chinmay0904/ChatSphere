package com.chatsphere.block.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record BlockRequest(
    @NotNull UUID blockedUserId
) {}