package com.chatsphere.conversation.repository;

import com.chatsphere.conversation.entity.Conversation;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConversationRepository extends JpaRepository<Conversation, UUID> {

    /** Idempotent DIRECT lookup by canonical sorted-uuid key. */
    Optional<Conversation> findByDirectKey(String directKey);

    /**
     * Creates the DIRECT row unless the canonical key already exists. The unique index on
     * direct_key makes this safe under concurrent requests; no duplicate thread can be created.
     */
    @Modifying
    @Query(value = """
            INSERT INTO conversations (id, type, direct_key, created_by, created_at, updated_at)
            VALUES (:id, 'DIRECT', :directKey, :createdBy, now(), now())
            ON CONFLICT (direct_key) WHERE direct_key IS NOT NULL DO NOTHING
            """, nativeQuery = true)
    int insertDirectIfAbsent(@Param("id") UUID id,
                             @Param("directKey") String directKey,
                             @Param("createdBy") UUID createdBy);

    /** Serialises sequence allocation for one conversation inside a send transaction. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Conversation c where c.id = :id")
    Optional<Conversation> findByIdForUpdate(@Param("id") UUID id);

    /** Conversations the caller participates in, newest activity first. */
    @Query("""
            select c from Conversation c
            where exists (
                select 1 from ConversationParticipant p
                where p.id.conversationId = c.id and p.id.userId = :userId
            )
            order by coalesce(c.lastMessageAt, c.createdAt) desc, c.id desc
            """)
    List<Conversation> findForUser(@Param("userId") UUID userId, Pageable pageable);
}
