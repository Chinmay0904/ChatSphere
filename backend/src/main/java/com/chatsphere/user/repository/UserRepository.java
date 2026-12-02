package com.chatsphere.user.repository;

import com.chatsphere.user.entity.User;
import java.util.List;
import java.util.Optional;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByUsernameIgnoreCase(String username);

    Optional<User> findByEmailIgnoreCaseOrUsernameIgnoreCase(String email, String username);

    boolean existsByUsernameIgnoreCaseAndIdNot(String username, UUID id);

    /**
     * Prefix search over username and display name, excluding the caller and non-active accounts.
     * Uses ux_users_username_lower / ix_users_display_name_lower where the planner can.
     */
    @Query("""
            select u from User u
            where u.id <> :callerId
              and u.accountStatus = com.chatsphere.user.entity.User.AccountStatus.ACTIVE
              and (lower(u.username) like lower(concat(:query, '%'))
                   or lower(u.displayName) like lower(concat(:query, '%')))
            order by u.displayName asc
            """)
    List<User> search(@Param("callerId") UUID callerId,
                      @Param("query") String query,
                      Pageable pageable);

    /** Mirrors the in-memory presence adapter so profile reads see the same online state. */
    @Modifying
    @Query("""
            update User u set u.status = :status, u.lastSeenAt = :lastSeenAt
            where u.id = :userId
            """)
    int updatePresence(@Param("userId") UUID userId,
                       @Param("status") User.Status status,
                       @Param("lastSeenAt") Instant lastSeenAt);
}
