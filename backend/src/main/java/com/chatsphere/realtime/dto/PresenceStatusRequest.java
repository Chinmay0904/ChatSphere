package com.chatsphere.realtime.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record PresenceStatusRequest(
        @NotNull(message = "userId is required.")
        UUID userId
) {
}
