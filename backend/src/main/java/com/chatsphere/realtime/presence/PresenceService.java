package com.chatsphere.realtime.presence;

import java.time.Instant;
import java.util.UUID;

/**
 * Presence is intentionally behind an interface: this phase uses a single-instance in-memory
 * adapter, and Phase 6 can supply a Redis-backed implementation without changing callers.
 */
public interface PresenceService {

    void sessionConnected(UUID userId, String username, String sessionId);

    void heartbeat(UUID userId, String sessionId);

    void sessionDisconnected(UUID userId, String sessionId);

    boolean isOnline(UUID userId);

    int sessionCount(UUID userId);

    String status(UUID userId);

    Instant lastSeenAt(UUID userId);
}
