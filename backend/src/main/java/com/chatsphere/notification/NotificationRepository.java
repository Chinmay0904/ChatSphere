package com.chatsphere.notification;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    List<Notification> findByUserIdOrderByCreatedAtDesc(UUID userId);

    List<Notification> findByUserIdAndReadAtIsNullOrderByCreatedAtDesc(UUID userId);

    @Query("select n from Notification n where n.userId = :userId and n.readAt is null and n.createdAt > :since")
    List<Notification> findUnreadSince(UUID userId, Instant since);

    @Modifying
    @Query("update Notification n set n.readAt = :now where n.id = :id")
    int markRead(@Param("id") UUID id, @Param("now") Instant now);

    @Query("select count(n) from Notification n where n.userId = :userId and n.readAt is null")
    long countUnreadByUser(UUID userId);
}
