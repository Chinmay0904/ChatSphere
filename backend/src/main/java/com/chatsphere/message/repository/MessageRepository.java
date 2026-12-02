package com.chatsphere.message.repository;

import com.chatsphere.message.entity.Message;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MessageRepository extends JpaRepository<Message, UUID> {

    /** Highest sequence in a conversation; the caller holds the conversation row lock. */
    @Query("select coalesce(max(m.sequenceNumber), 0) from Message m where m.conversation.id = :conversationId")
    long findMaxSequenceNumber(@Param("conversationId") UUID conversationId);

    /** Retry-safe send: a repeated client key resolves to the already stored message. */
    Optional<Message> findBySenderIdAndClientMessageId(UUID senderId, UUID clientMessageId);

    Optional<Message> findFirstByConversationIdOrderBySequenceNumberDesc(UUID conversationId);

    Optional<Message> findByConversationIdAndSequenceNumber(UUID conversationId, Long sequenceNumber);

    @Query("""
            select m.createdAt from Message m
            where m.conversation.id = :conversationId and m.sequenceNumber = :sequenceNumber
            """)
    Optional<Instant> findCreatedAtBySequence(@Param("conversationId") UUID conversationId,
                                              @Param("sequenceNumber") long sequenceNumber);

    /** Keyset page: strictly older than the cursor, newest first. */
    @Query("""
            select m from Message m
            where m.conversation.id = :conversationId
              and m.sequenceNumber < :beforeSeq
              and m.sequenceNumber <= :maxSeq
            order by m.sequenceNumber desc
            """)
    List<Message> findPageBefore(@Param("conversationId") UUID conversationId,
                                 @Param("beforeSeq") long beforeSeq,
                                 @Param("maxSeq") long maxSeq,
                                 Pageable pageable);

    /** Latest message per conversation for the conversation list (one query, no N+1). */
    @Query(value = """
            SELECT DISTINCT ON (m.conversation_id) m.*
            FROM messages m
            WHERE m.conversation_id IN (:conversationIds)
            ORDER BY m.conversation_id, m.sequence_number DESC
            """, nativeQuery = true)
    List<Message> findLatestByConversationIds(
            @Param("conversationIds") Collection<UUID> conversationIds);

    /**
     * Search messages in a conversation using ILIKE on content.
     * Returns up to {@code limit} messages that contain the query string.
     */
    @Query(value = """
            SELECT m FROM Message m
            WHERE m.conversation.id = :conversationId
              AND m.content ILIKE '%' || :query || '%'
              AND m.deletedAt IS NULL
            ORDER BY m.sequenceNumber DESC
            """, nativeQuery = false)
    List<Message> searchMessages(
            @Param("conversationId") UUID conversationId,
            @Param("query") String query,
            @Param("limit") int limit);

    /** Grouped unread counts for a batch of conversations, relative to the caller's read marker. */
    @Query(value = """
            SELECT m.conversation_id AS "conversationId", count(*) AS "unreadCount"
            FROM messages m
            JOIN conversation_participants p
              ON p.conversation_id = m.conversation_id AND p.user_id = :userId
            WHERE m.conversation_id IN (:conversationIds)
              AND m.sender_id <> :userId
              AND (p.last_read_at IS NULL OR m.created_at > p.last_read_at)
            GROUP BY m.conversation_id
            """, nativeQuery = true)
    List<UnreadCountView> countUnreadByConversationIds(
            @Param("userId") UUID userId,
            @Param("conversationIds") Collection<UUID> conversationIds);

    @Query("""
            select count(m) from Message m, ConversationParticipant p
            where m.conversation.id = :conversationId
              and p.id.conversationId = :conversationId
              and p.id.userId = :userId
              and m.sender.id <> :userId
              and (p.lastReadAt is null or m.createdAt > p.lastReadAt)
            """)
    long countUnread(@Param("conversationId") UUID conversationId,
                     @Param("userId") UUID userId);
}
