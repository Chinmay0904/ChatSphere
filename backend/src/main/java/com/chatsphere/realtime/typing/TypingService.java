package com.chatsphere.realtime.typing;

import com.chatsphere.realtime.RealtimePublisher;
import com.chatsphere.realtime.dto.TypingEvent;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Typing state lives only in memory and is scoped to a conversation + user. Repeated START
 * events extend the lease without re-broadcasting, so keystrokes cannot flood the topic.
 */
@Service
public class TypingService {

    static final Duration TYPING_TTL = Duration.ofSeconds(4);

    private final Map<Key, State> states = new ConcurrentHashMap<>();
    private final RealtimePublisher publisher;

    public TypingService(RealtimePublisher publisher) {
        this.publisher = publisher;
    }

    public void typing(UUID conversationId, UUID userId, String username, String displayName,
                       boolean typing) {
        Key key = new Key(conversationId, userId);
        Instant now = Instant.now();

        if (typing) {
            State existing = states.get(key);
            Instant expiresAt = now.plus(TYPING_TTL);

            if (existing != null && existing.expiresAt().isAfter(now)) {
                states.put(key, existing.withExpiresAt(expiresAt));
                return;
            }

            State state = new State(username, displayName, expiresAt);
            states.put(key, state);
            publisher.publishTyping(new TypingEvent(conversationId, userId, username, displayName,
                    true, expiresAt));
            return;
        }

        State removed = states.remove(key);
        if (removed != null) {
            publisher.publishTyping(new TypingEvent(conversationId, userId, username, displayName,
                    false, now));
        }
    }

    /** Sends TYPING_STOPPED for states whose lease elapsed without a stop event. */
    @Scheduled(fixedDelay = 1000)
    public void expireTypingStates() {
        Instant now = Instant.now();

        for (Map.Entry<Key, State> entry : states.entrySet()) {
            if (entry.getValue().expiresAt().isBefore(now)) {
                Key key = entry.getKey();
                State state = states.remove(key);
                if (state != null) {
                    publisher.publishTyping(new TypingEvent(key.conversationId(), key.userId(),
                            state.username(), state.displayName(), false, now));
                }
            }
        }
    }

    private record Key(UUID conversationId, UUID userId) {
    }

    private record State(String username, String displayName, Instant expiresAt) {
        State withExpiresAt(Instant nextExpiry) {
            return new State(username, displayName, nextExpiry);
        }
    }
}
