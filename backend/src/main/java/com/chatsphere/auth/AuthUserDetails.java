package com.chatsphere.auth;

import com.chatsphere.user.entity.User;
import java.io.Serial;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Principal stored in the HTTP session. Carries the user id so controllers never have to look the
 * caller up by username, and exposes account status through {@link #isEnabled()}.
 */
public final class AuthUserDetails implements UserDetails {

    @Serial
    private static final long serialVersionUID = 1L;

    private final UUID id;
    private final String username;
    private final String displayName;
    private final String passwordHash;
    private final User.Role role;
    private final boolean enabled;

    public AuthUserDetails(UUID id, String username, String displayName, String passwordHash,
                           User.Role role, boolean enabled) {
        this.id = id;
        this.username = username;
        this.displayName = displayName;
        this.passwordHash = passwordHash;
        this.role = role;
        this.enabled = enabled;
    }

    public static AuthUserDetails from(User user) {
        return new AuthUserDetails(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getPasswordHash(),
                user.getRole(),
                user.getAccountStatus() == User.AccountStatus.ACTIVE);
    }

    public UUID id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public User.Role role() {
        return role;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
