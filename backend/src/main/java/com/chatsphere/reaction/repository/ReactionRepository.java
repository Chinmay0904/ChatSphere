package com.chatsphere.reaction.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.chatsphere.reaction.entity.Reaction;

@Repository
public interface ReactionRepository extends JpaRepository<Reaction, UUID> {

    Optional<Reaction> findByUserIdAndMessageIdAndEmoji(UUID userId, UUID messageId, String emoji);

    @Query("SELECT r FROM Reaction r WHERE r.message.id = :messageId ORDER BY r.createdAt ASC")
    List<Reaction> findByMessageId(@Param("messageId") UUID messageId);

    @Query("SELECT r FROM Reaction r WHERE r.message.conversation.id = :conversationId ORDER BY r.createdAt ASC")
    List<Reaction> findByConversationId(@Param("conversationId") UUID conversationId);

    @Query("SELECT COUNT(r) FROM Reaction r WHERE r.message.id = :messageId")
    long countByMessageId(@Param("messageId") UUID messageId);

    @Query("SELECT r.emoji, COUNT(r) FROM Reaction r WHERE r.message.id = :messageId GROUP BY r.emoji")
    List<Object[]> countByEmojiGroupedByMessageId(@Param("messageId") UUID messageId);

    List<Reaction> findByUserId(UUID userId);

    @Query("SELECT DISTINCT r.message.id FROM Reaction r WHERE r.userId = :userId")
    List<UUID> findMessageIdsReactingToByUser(@Param("userId") UUID userId);
}