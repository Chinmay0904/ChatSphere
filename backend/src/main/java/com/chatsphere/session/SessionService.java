package com.chatsphere.session;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.chatsphere.session.entity.UserSession;
import com.chatsphere.session.repository.UserSessionRepository;
import com.chatsphere.user.entity.User;
import com.chatsphere.user.repository.UserRepository;

@Service
public class SessionService {

    private final UserSessionRepository sessionRepository;
    private final UserRepository userRepository;
    private final long sessionTimeoutMs;

    public SessionService(
        UserSessionRepository sessionRepository,
        UserRepository userRepository,
        @Value("${app.session.timeout-ms:86400000}") long sessionTimeoutMs
    ) {
        this.sessionRepository = sessionRepository;
        this.userRepository = userRepository;
        this.sessionTimeoutMs = sessionTimeoutMs;
    }

    public UserSession createSession(UUID userId, String deviceName, String ipAddress) {
        User user = userRepository.getReferenceById(userId);
        String token = generateSessionToken();

        UserSession session = new UserSession();
        session.setUser(user);
        session.setSessionToken(token);
        session.setDeviceName(deviceName);
        session.setIpAddress(ipAddress);
        session.setCreatedAt(Instant.now());
        session.setLastActivityAt(Instant.now());
        session.setExpiresAt(Instant.now().plusMillis(sessionTimeoutMs));

        return sessionRepository.save(session);
    }

    public UserSession refreshSessionActivity(String sessionToken) {
        UserSession session = sessionRepository.findBySessionToken(sessionToken)
            .orElseThrow(() -> new IllegalArgumentException("Invalid session"));

        if (session.getExpiresAt().isBefore(Instant.now())) {
            sessionRepository.delete(session);
            throw new IllegalStateException("Session expired");
        }

        session.setLastActivityAt(Instant.now());
        return sessionRepository.save(session);
    }

    public void revokeSession(String sessionToken) {
        sessionRepository.deleteBySessionToken(sessionToken);
    }

    private String generateSessionToken() {
        SecureRandom random = new SecureRandom();
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}