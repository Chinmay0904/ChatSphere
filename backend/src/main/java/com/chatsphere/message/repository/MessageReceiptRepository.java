package com.chatsphere.message.repository;

import com.chatsphere.message.entity.MessageReceipt;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MessageReceiptRepository
        extends JpaRepository<MessageReceipt, MessageReceipt.ReceiptId> {

    /**
     * Marks every message up to the acknowledged sequence as delivered for one recipient.
     * Idempotent: an existing delivered_at is preserved.
     */
    @Modifying
    @Query(value = """
            INSERT INTO message_receipts (message_id, user_id, delivered_at)
            SELECT m.id, :userId, now()
            FROM messages m
            WHERE m.conversation_id = :conversationId
              AND m.sequence_number <= :upToSequence
              AND m.sender_id <> :userId
            ON CONFLICT (message_id, user_id)
            DO UPDATE SET delivered_at = COALESCE(message_receipts.delivered_at, EXCLUDED.delivered_at)
            """, nativeQuery = true)
    int markDelivered(@Param("conversationId") UUID conversationId,
                      @Param("userId") UUID userId,
                      @Param("upToSequence") long upToSequence);

    /** Read implies delivered. Existing timestamps are preserved. */
    @Modifying
    @Query(value = """
            INSERT INTO message_receipts (message_id, user_id, delivered_at, read_at)
            SELECT m.id, :userId, now(), now()
            FROM messages m
            WHERE m.conversation_id = :conversationId
              AND m.sequence_number <= :upToSequence
              AND m.sender_id <> :userId
            ON CONFLICT (message_id, user_id)
            DO UPDATE SET delivered_at = COALESCE(message_receipts.delivered_at, EXCLUDED.delivered_at),
                          read_at = COALESCE(message_receipts.read_at, EXCLUDED.read_at)
            """, nativeQuery = true)
    int markRead(@Param("conversationId") UUID conversationId,
                 @Param("userId") UUID userId,
                 @Param("upToSequence") long upToSequence);

    @Query(value = """
            SELECT r.message_id AS "messageId",
                   count(r.delivered_at) AS "deliveredCount",
                   count(r.read_at) AS "readCount"
            FROM message_receipts r
            WHERE r.message_id IN (:messageIds)
            GROUP BY r.message_id
            """, nativeQuery = true)
    List<ReceiptSummaryView> summarize(@Param("messageIds") Collection<UUID> messageIds);

    /** Distinct senders whose messages were acknowledged, used to address receipt events. */
    @Query("""
            select distinct m.sender.id from Message m
            where m.conversation.id = :conversationId
              and m.sequenceNumber <= :upToSequence
              and m.sender.id <> :userId
            """)
    List<UUID> findAcknowledgedSenderIds(@Param("conversationId") UUID conversationId,
                                        @Param("userId") UUID userId,
                                        @Param("upToSequence") long upToSequence);
}
