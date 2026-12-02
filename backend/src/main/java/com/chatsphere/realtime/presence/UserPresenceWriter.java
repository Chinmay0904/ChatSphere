package com.chatsphere.realtime.presence;

import com.chatsphere.user.entity.User;
import com.chatsphere.user.repository.UserRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Keeps users.status / last_seen_at in step with the in-memory connection registry. */
@Service
public class UserPresenceWriter {

    private final UserRepository userRepository;

    public UserPresenceWriter(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional
    public void update(UUID userId, User.Status status, Instant at) {
        userRepository.updatePresence(userId, status, at);
    }
}
