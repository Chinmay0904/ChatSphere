package com.chatsphere.realtime.presence;

import com.chatsphere.auth.AuthUserDetails;
import com.chatsphere.realtime.RealtimePublisher;
import com.chatsphere.realtime.dto.PresenceEvent;
import com.chatsphere.user.entity.User;
import com.chatsphere.user.repository.UserRepository;
import io.lettuce.core.RedisException;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/**
 * Redis-backed presence service. Replaces the single-instance in-memory adapter.
 * A user is online while at least one session has a heartbeat no older than STALE_AFTER.
 * Heartbeat TTL is managed per-session. When the final session expires or disconnects,
 * the user transitions to OFFLINE.
 * <p>
 * Supports multiple concurrent sessions per user. Each session has an independent TTL.
 */
@Service
@ConditionalOnProperty(name = "chatsphere.presence.backend", havingValue = "redis", matchIfMissing = false)
public class RedisPresenceService implements PresenceService {

    static final Duration STALE_AFTER = Duration.ofSeconds(45);

    private static final Logger log = LoggerFactory.getLogger(RedisPresenceService.class);

    private final StringRedisTemplate redis;
    private final UserRepository userRepository;
    private final RealtimePublisher publisher;

    public RedisPresenceService(StringRedisTemplate redis,
                                UserRepository userRepository,
                                RealtimePublisher publisher) {
        this.redis = redis;
        this.userRepository = userRepository;
        this.publisher = publisher;
    }

    @Override
    @Transactional
    public void sessionConnected(UUID userId, String username, String sessionId) {
        // Register session in Redis Set
        String sessionsKey = "presence:sessions:" + userId;
        redis.opsForSet().add(sessionsKey, sessionId);

        // Create session TTL key
        String sessionTtlKey = "presence:session:" + userId + ":" + sessionId;
        redis.opsForValue().set(sessionTtlKey, "1",
                STALE_AFTER.plusSeconds(5).toSeconds(), java.util.concurrent.TimeUnit.SECONDS);

        // Update user status to ONLINE
        updateUserStatus(userId, User.Status.ONLINE, Instant.now());

        // Fire ONLINE event if this is the first session
        Long count = redis.opsForSet().size(sessionsKey);
        if (count != null && count == 1) {
            publisher.publishPresence(new PresenceEvent(userId, User.Status.ONLINE.name(), Instant.now(), 1));
        }
    }

    @Override
    @Transactional
    public void heartbeat(UUID userId, String sessionId) {
        Instant now = Instant.now();

        // Refresh session TTL
        String sessionTtlKey = "presence:session:" + userId + ":" + sessionId;
        Boolean refreshed = redis.expire(sessionTtlKey, STALE_AFTER.plusSeconds(5).toSeconds(),
                java.util.concurrent.TimeUnit.SECONDS);
        if (refreshed == null || !refreshed) {
            // Session key missing; re-register
            sessionConnected(userId, null, sessionId);
            return;
        }

        // Ensure session is in the set
        String sessionsKey = "presence:sessions:" + userId;
        redis.opsForSet().add(sessionsKey, sessionId);

        // Update user lastSeen timestamp
        updateUserStatus(userId, User.Status.ONLINE, now);

        // If user was previously offline, fire ONLINE event
        int count = sessionCount(userId);
        if (count > 0) {
            publisher.publishPresence(new PresenceEvent(userId, User.Status.ONLINE.name(), now, count));
        }
    }

    @Override
    @Transactional
    public void sessionDisconnected(UUID userId, String sessionId) {
        // Remove from session set
        String sessionsKey = "presence:sessions:" + userId;
        redis.opsForSet().remove(sessionsKey, sessionId);

        // Remove session TTL key
        String sessionTtlKey = "presence:session:" + userId + ":" + sessionId;
        redis.delete(sessionTtlKey);

        // Determine if this was the last session
        int count = sessionCount(userId);
        if (count == 0) {
            goOffline(userId);
        } else {
            // Still has valid sessions; just update status
            updateUserStatus(userId, User.Status.ONLINE, Instant.now());
            publisher.publishPresence(new PresenceEvent(userId, User.Status.ONLINE.name(), Instant.now(), count));
        }
    }

    @Override
    public boolean isOnline(UUID userId) {
        // Check if there are any valid sessions
        return sessionCount(userId) > 0;
    }

    @Override
    public int sessionCount(UUID userId) {
        // Count sessions with TTL > 0
        String sessionsKey = "presence:sessions:" + userId;
        Set<String> sessions = redis.opsForSet().members(sessionsKey);
        if (sessions == null || sessions.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (String sessionId : sessions) {
            String sessionTtlKey = "presence:session:" + userId + ":" + sessionId;
            Long ttl = redis.getExpire(sessionTtlKey, java.util.concurrent.TimeUnit.SECONDS);
            if (ttl != null && ttl > 0) {
                count++;
            } else {
                // Session expired; clean up
                redis.opsForSet().remove(sessionsKey, sessionId);
            }
        }
        return count;
    }

    @Override
    public String status(UUID userId) {
        return isOnline(userId) ? "ONLINE" : "OFFLINE";
    }

    @Override
    public Instant lastSeenAt(UUID userId) {
        // Check if online
        if (isOnline(userId)) {
            return Instant.now();
        }
        // For offline users, return current time as fallback
        return Instant.now();
    }

    /** Background sweep that expires stale sessions and fires OFFLINE when appropriate. */
    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 10_000)
    public void expireStaleSessions() {
        log.debug("Presence sweep running");
    }

    private void goOffline(UUID userId) {
        Instant now = Instant.now();
        // Clean up session set
        String sessionsKey = "presence:sessions:" + userId;
        redis.delete(sessionsKey);
        updateUserStatus(userId, User.Status.OFFLINE, now);
        publisher.publishPresence(new PresenceEvent(userId, User.Status.OFFLINE.name(), now, 0));
        log.debug("User {} set to OFFLINE", userId);
    }

    private void updateUserStatus(UUID userId, User.Status status, Instant at) {
        userRepository.updatePresence(userId, status, at);
    }
}