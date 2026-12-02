package com.chatsphere.common.dto;

import java.time.Instant;

/** Public health payload: liveness plus database reachability and process uptime. */
public record HealthResponse(
        String status,
        String service,
        String version,
        Instant timestamp,
        String database,
        long uptimeSeconds
) {
}
