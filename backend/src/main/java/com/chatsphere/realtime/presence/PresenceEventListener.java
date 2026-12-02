package com.chatsphere.realtime.presence;

import com.chatsphere.auth.AuthUserDetails;
import java.security.Principal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/** Owns the session-id to user mapping needed when a disconnect frame has no principal. */
@Component
public class PresenceEventListener {

    private final PresenceService presenceService;
    private final Map<String, UUID> sessionOwners = new ConcurrentHashMap<>();

    public PresenceEventListener(PresenceService presenceService) {
        this.presenceService = presenceService;
    }

    @EventListener
    public void onConnected(SessionConnectedEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        UUID userId = userId(accessor.getUser());
        String sessionId = accessor.getSessionId();

        if (userId != null && sessionId != null) {
            sessionOwners.put(sessionId, userId);
            presenceService.sessionConnected(userId, username(accessor.getUser()), sessionId);
        }
    }

    @EventListener
    public void onDisconnected(SessionDisconnectEvent event) {
        String sessionId = event.getSessionId();
        UUID userId = event.getUser() == null
                ? sessionOwners.remove(sessionId)
                : userId(event.getUser());

        if (userId == null) {
            userId = sessionOwners.remove(sessionId);
        }

        if (userId != null) {
            presenceService.sessionDisconnected(userId, sessionId);
        }
    }

    private UUID userId(Principal principal) {
        if (principal instanceof Authentication authentication
                && authentication.getPrincipal() instanceof AuthUserDetails details) {
            return details.id();
        }
        return null;
    }

    private String username(Principal principal) {
        if (principal instanceof Authentication authentication
                && authentication.getPrincipal() instanceof AuthUserDetails details) {
            return details.getUsername();
        }
        return principal == null ? null : principal.getName();
    }
}
