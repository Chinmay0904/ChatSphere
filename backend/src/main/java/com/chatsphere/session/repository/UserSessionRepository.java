package com.chatsphere.session.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.chatsphere.session.entity.UserSession;

@Repository
public interface UserSessionRepository extends JpaRepository<UserSession, UUID> {

    Optional<UserSession> findBySessionToken(String sessionToken);

    List<UserSession> findByUserId(UUID userId);

    @Query("SELECT us FROM UserSession us WHERE us.user.id = :userId AND us.expiresAt > CURRENT_TIMESTAMP")
    List<UserSession> findActiveSessions(@Param("userId") UUID userId);

    @Query("SELECT COUNT(us) FROM UserSession us WHERE us.user.id = :userId AND us.expiresAt > CURRENT_TIMESTAMP")
    long countActiveSessions(@Param("userId") UUID userId);

    void deleteBySessionToken(String sessionToken);

    @Query("DELETE FROM UserSession us WHERE us.user.id = :userId AND us.id != :excludeId AND us.expiresAt > CURRENT_TIMESTAMP")
    void revokeAllSessionsExcept(@Param("userId") UUID userId, @Param("excludeId") UUID excludeId);
}