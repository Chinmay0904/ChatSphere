package com.chatsphere.session.session;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.chatsphere.session.dto.ActiveSessionResponse;
import com.chatsphere.session.entity.UserSession;
import com.chatsphere.session.repository.UserSessionRepository;

@RestController
@RequestMapping({"/api/v1/sessions", "/api/sessions"})
public class SessionController {

    private final UserSessionRepository sessionRepository;

    public SessionController(UserSessionRepository sessionRepository) {
        this.sessionRepository = sessionRepository;
    }

    @GetMapping("/active")
    public ResponseEntity<List<ActiveSessionResponse>> getActiveSessions(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser
    ) {
        List<UserSession> activeSessions = sessionRepository.findActiveSessions(currentUser.id());
        return ResponseEntity.ok(activeSessions.stream()
            .map(ActiveSessionResponse::from)
            .toList());
    }

    @DeleteMapping("/{sessionId}")
    public ResponseEntity<Void> revokeSession(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser,
        @PathVariable UUID sessionId
    ) {
        UserSession session = sessionRepository.findById(sessionId)
            .orElseThrow(() -> new IllegalArgumentException("Session not found"));

        // Only the session owner can revoke their own sessions
        if (!session.getUser().getId().equals(currentUser.id())) {
            return ResponseEntity.status(403).build();
        }

        sessionRepository.delete(session);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/revoke-all-except/{sessionId}")
    public ResponseEntity<Void> revokeAllOtherSessions(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser,
        @PathVariable UUID sessionId
    ) {
        UserSession currentSession = sessionRepository.findById(sessionId)
            .orElseThrow(() -> new IllegalArgumentException("Session not found"));

        // Only the session owner can revoke their sessions
        if (!currentSession.getUser().getId().equals(currentUser.id())) {
            return ResponseEntity.status(403).build();
        }

        sessionRepository.revokeAllSessionsExcept(currentUser.id(), sessionId);
        return ResponseEntity.noContent().build();
    }
}