package com.chatsphere.auth;

import com.chatsphere.auth.dto.LoginRequest;
import com.chatsphere.auth.dto.RegisterRequest;
import com.chatsphere.exception.ConflictException;
import com.chatsphere.exception.InvalidCredentialsException;
import com.chatsphere.exception.SuspendedAccountException;
import com.chatsphere.user.entity.User;
import com.chatsphere.user.repository.UserRepository;
import java.time.Instant;
import java.util.Locale;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Registration, credential verification and login bookkeeping. */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
    }

    @Transactional
    public User register(RegisterRequest request) {
        String username = request.username().trim().toLowerCase(Locale.ROOT);
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("email", "An account with that email already exists.");
        }
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new ConflictException("username", "That username is already taken.");
        }

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setDisplayName(request.displayName().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(User.Role.USER);
        user.setStatus(User.Status.OFFLINE);
        user.setAccountStatus(User.AccountStatus.ACTIVE);
        user.setLastLoginAt(Instant.now());

        return userRepository.saveAndFlush(user);
    }

    /**
     * Verifies the identifier/password pair. Unknown accounts, wrong passwords and malformed
     * identifiers all produce the same 401; a suspended account is the only distinguishable case.
     */
    @Transactional
    public AuthUserDetails login(LoginRequest request) {
        try {
            var authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.identifier().trim(), request.password()));

            AuthUserDetails principal = (AuthUserDetails) authentication.getPrincipal();
            userRepository.findById(principal.id()).ifPresent(user -> {
                user.setLastLoginAt(Instant.now());
                userRepository.save(user);
            });
            return principal;
        } catch (DisabledException ex) {
            throw new SuspendedAccountException();
        } catch (AuthenticationException ex) {
            throw new InvalidCredentialsException();
        }
    }
}
