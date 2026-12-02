package com.chatsphere.event;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    List<OutboxEvent> findByPublishedAtIsNullOrderByCreatedAtAsc();

    @Modifying
    @Query("update OutboxEvent o set o.publishedAt = :now, o.lastError = null where o.id = :id")
    int markPublished(@Param("id") UUID id, @Param("now") Instant now);

    @Modifying
    @Query("update OutboxEvent o set o.attempts = o.attempts + 1, o.lastError = :error where o.id = :id")
    int markFailed(@Param("id") UUID id, @Param("error") String error);
}
