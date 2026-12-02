package com.chatsphere.user.service;

import com.chatsphere.exception.ConflictException;
import com.chatsphere.exception.NotFoundException;
import com.chatsphere.user.dto.UpdateProfileRequest;
import com.chatsphere.user.dto.UserResponse;
import com.chatsphere.user.dto.UserSummary;
import com.chatsphere.user.entity.User;
import com.chatsphere.user.repository.UserRepository;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Own-profile reads/updates plus the directory search. Authorization is the caller's own id. */
@Service
@Transactional(readOnly = true)
public class UserService {

    private static final int SEARCH_LIMIT_DEFAULT = 20;
    private static final int SEARCH_LIMIT_MAX = 50;

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public UserResponse getById(UUID id) {
        return UserResponse.from(requireUser(id));
    }

    @Transactional
    public UserResponse updateProfile(UUID id, UpdateProfileRequest request) {
        User user = requireUser(id);

        String displayName = trimToNull(request.displayName());
        if (displayName != null) {
            user.setDisplayName(displayName);
        }

        String username = trimToNull(request.username());
        if (username != null) {
            String normalized = username.toLowerCase(Locale.ROOT);
            if (!normalized.equals(user.getUsername())
                    && userRepository.existsByUsernameIgnoreCaseAndIdNot(normalized, id)) {
                throw new ConflictException("username", "That username is already taken.");
            }
            user.setUsername(normalized);
        }

        if (request.bio() != null) {
            user.setBio(trimToNull(request.bio()));
        }

        if (request.avatarUrl() != null) {
            user.setAvatarUrl(trimToNull(request.avatarUrl()));
        }

        return UserResponse.from(userRepository.saveAndFlush(user));
    }

    public List<UserSummary> search(UUID callerId, String query, Integer limit) {
        String term = query == null ? "" : query.trim();
        if (term.isEmpty()) {
            return List.of();
        }

        int size = limit == null ? SEARCH_LIMIT_DEFAULT : Math.max(1, Math.min(limit, SEARCH_LIMIT_MAX));

        return userRepository.search(callerId, term, PageRequest.of(0, size)).stream()
                .map(this::toSummary)
                .toList();
    }

    private User requireUser(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("User not found."));
    }

    private UserSummary toSummary(User user) {
        return new UserSummary(user.getId(), user.getUsername(), user.getDisplayName(),
                user.getAvatarUrl());
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }
}
