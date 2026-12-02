package com.chatsphere.realtime.presence;

import com.chatsphere.realtime.RealtimePublisher;
import com.chatsphere.realtime.dto.PresenceEvent;
import com.chatsphere.user.entity.User;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Single-instance presence. A user is online while at least one session has a heartbeat no older
 * than {@link #STALE_AFTER}. A dropped socket normally produces a disconnect event; the sweep is
 * the backstop for an abrupt browser/network loss.
 */
@Service
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "chatsphere.presence.backend", havingValue = "memory", matchIfMissing = true)
public class InMemoryPresenceService implements PresenceService {

    static final Duration STALE_AFTER = Duration.ofSeconds(45);

    private static final Logger log = LoggerFactory.getLogger(InMemoryPresenceService.class);

    private final Map<UUID, Map<String, Instant>> sessions = new ConcurrentHashMap<>();
    private final Map<UUID, Instant> lastSeen = new ConcurrentHashMap<>();

    private final RealtimePublisher publisher;
    private final UserPresenceWriter presenceWriter;

    public InMemoryPresenceService(RealtimePublisher publisher,
                                   UserPresenceWriter presenceWriter) {
        this.publisher = publisher;
        this.presenceWriter = presenceWriter;
    }

    @Override
    public void sessionConnected(UUID userId, String username, String sessionId) {
        Instant now = Instant.now();
        boolean[] firstSession = {false};

        sessions.compute(userId, (id, existing) -> {
            Map<String, Instant> userSessions = existing == null
                    ? new ConcurrentHashMap<>()
                    : existing;
            firstSession[0] = userSessions.isEmpty();
            userSessions.put(sessionId, now);
            return userSessions;
        });

        lastSeen.put(userId, now);
        presenceWriter.update(userId, User.Status.ONLINE, now);

        if (firstSession[0]) {
            publisher.publishPresence(new PresenceEvent(userId, "ONLINE", now, sessionCount(userId)));
        }
    }

    @Override
    public void heartbeat(UUID userId, String sessionId) {
        Instant now = Instant.now();
        Map<String, Instant> userSessions = sessions.get(userId);

        if (userSessions == null || !userSessions.containsKey(sessionId)) {
            // A heartbeat can arrive after a sweep removed a still-live socket; re-register it.
            sessionConnected(userId, null, sessionId);
            return;
        }

        userSessions.put(sessionId, now);
        lastSeen.put(userId, now);
        presenceWriter.update(userId, User.Status.ONLINE, now);
    }

    @Override
    public void sessionDisconnected(UUID userId, String sessionId) {
        if (userId == null) {
            return;
        }

        boolean[] lastSession = {false};
        sessions.computeIfPresent(userId, (id, userSessions) -> {
            userSessions.remove(sessionId);
            lastSession[0] = userSessions.isEmpty();
            return lastSession[0] ? null : userSessions;
        });

        if (lastSession[0]) {
            goOffline(userId);
        }
    }

    @Override
    public boolean isOnline(UUID userId) {
        return sessionCount(userId) > 0;
    }

    @Override
    public int sessionCount(UUID userId) {
        Map<String, Instant> userSessions = sessions.get(userId);
        if (userSessions == null) {
            return 0;
        }
        Instant cutoff = Instant.now().minus(STALE_AFTER);
        return (int) userSessions.values().stream()
                .filter(seen -> seen.isAfter(cutoff))
                .count();
    }

    @Override
    public String status(UUID userId) {
        return isOnline(userId) ? "ONLINE" : "OFFLINE";
    }

    @Override
    public Instant lastSeenAt(UUID userId) {
        return lastSeen.getOrDefault(userId, Instant.EPOCH);
    }

    /** Removes stale sessions so a killed browser cannot remain online forever. */
    @Scheduled(fixedDelay = 10_000)
    public void expireStaleSessions() {
        Instant cutoff = Instant.now().minus(STALE_AFTER);

        for (Map.Entry<UUID, Map<String, Instant>> entry : sessions.entrySet()) {
            UUID userId = entry.getKey();
            Map<String, Instant> userSessions = entry.getValue();

            userSessions.entrySet().removeIf(session -> session.getValue().isBefore(cutoff));

            if (userSessions.isEmpty()) {
                sessions.remove(userId, userSessions);
                goOffline(userId);
                log.debug("Presence expired for {}", userId);
            }
        }
    }

    private void goOffline(UUID userId) {
        Instant now = Instant.now();
        lastSeen.put(userId, now);
        presenceWriter.update(userId, User.Status.OFFLINE, now);
        publisher.publishPresence(new PresenceEvent(userId, "OFFLINE", now, 0));
    }
}
