package com.chatsphere.attachment.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.chatsphere.attachment.entity.Attachment;

@Repository
public interface AttachmentRepository extends JpaRepository<Attachment, UUID> {

    Optional<Attachment> findByStorageKey(String storageKey);

    Optional<Attachment> findByMessageIdAndCreatedBy(UUID messageId, UUID createdBy);

    List<Attachment> findByMessageId(UUID messageId);

    @Query("SELECT a FROM Attachment a WHERE a.message.conversation.id = :conversationId ORDER BY a.createdAt ASC")
    List<Attachment> findByConversationId(@Param("conversationId") UUID conversationId);
}
