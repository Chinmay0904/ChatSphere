package com.chatsphere.session.dto;

import java.time.Instant;
import java.util.UUID;

import com.chatsphere.session.entity.UserSession;

public record ActiveSessionResponse(
    UUID id,
    UUID userId,
    String deviceName,
    String ipAddress,
    Instant lastActivityAt,
    Instant createdAt,
    Instant expiresAt
) {
    public static ActiveSessionResponse from(UserSession s) {
        return new ActiveSessionResponse(
            s.getId(),
            s.getUser().getId(),
            s.getDeviceName(),
            s.getIpAddress(),
            s.getLastActivityAt(),
            s.getCreatedAt(),
            s.getExpiresAt()
        );
    }
}