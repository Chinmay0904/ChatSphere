package com.chatsphere.attachment.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.chatsphere.attachment.entity.Attachment;

@Repository
public interface AttachmentRepository extends JpaRepository<Attachment, UUID> {

    Optional<Attachment> findByStorageKey(String storageKey);

    Optional<Attachment> findByMessageIdAndCreatedBy(UUID messageId, UUID createdBy);
}