package com.chatsphere.reply.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.chatsphere.reply.entity.ReplyReference;

@Repository
public interface ReplyReferenceRepository extends JpaRepository<ReplyReference, UUID> {

    List<ReplyReference> findByMessageId(UUID messageId);

    Optional<ReplyReference> findByMessageIdAndOriginalMessageId(UUID messageId, UUID originalMessageId);

    @Query("SELECT r.originalMessage.id FROM ReplyReference r WHERE r.message.id = :messageId")
    List<UUID> findOriginalMessageIdsByMessageId(@Param("messageId") UUID messageId);

    @Query("SELECT r FROM ReplyReference r WHERE r.originalMessage.id = :originalMessageId")
    List<ReplyReference> findByOriginalMessageId(@Param("originalMessageId") UUID originalMessageId);

    @Query("SELECT r FROM ReplyReference r WHERE r.message.conversation.id = :conversationId ORDER BY r.createdAt ASC")
    List<ReplyReference> findByConversationId(@Param("conversationId") UUID conversationId);
}