package com.chatsphere.attachment;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.chatsphere.attachment.dto.AttachmentResponse;
import com.chatsphere.attachment.entity.Attachment;
import com.chatsphere.attachment.repository.AttachmentRepository;
import com.chatsphere.message.entity.Message;
import com.chatsphere.message.repository.MessageRepository;
import com.chatsphere.message.service.MessageService;

@Service
public class AttachmentService {

    private final AttachmentRepository attachmentRepository;
    private final MessageRepository messageRepository;
    private final MessageService messageService;
    private final Path storageRoot;

    public AttachmentService(
        AttachmentRepository attachmentRepository,
        MessageRepository messageRepository,
        MessageService messageService,
        @Value("${app.attachment.storage-path:./attachments}") Path storagePath
    ) {
        this.attachmentRepository = attachmentRepository;
        this.messageRepository = messageRepository;
        this.messageService = messageService;
        this.storageRoot = storagePath.toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.storageRoot);
        } catch (Exception e) {
            throw new RuntimeException("Cannot create attachment storage directory", e);
        }
    }

    public AttachmentResponse store(UUID userId, MultipartFile file, UUID messageId) {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("Empty file");
        }

        // Validate file type (simplified - real impl would check magic bytes)
        String contentType = file.getContentType();
        if (contentType == null || contentType.isBlank()) {
            throw new IllegalArgumentException("Missing content type");
        }

        long maxSize = 50L * 1024 * 1024; // 50MB
        if (file.getSize() > maxSize) {
            throw new IllegalArgumentException("File too large (max 50MB)");
        }

        Message message = messageRepository.findById(messageId)
            .orElseThrow(() -> new IllegalArgumentException("Message not found"));

        // Verify user owns the message or is a participant
        if (!message.getSender().getId().equals(userId)) {
            throw new SecurityException("Cannot attach to another user's message");
        }

        String storageKey = UUID.randomUUID().toString() + "_" +
            sanitizeFilename(file.getOriginalFilename());

        Path targetPath = storageRoot.resolve(storageKey);
        try {
            file.transferTo(targetPath);
        } catch (Exception e) {
            throw new RuntimeException("File storage failed", e);
        }

        Attachment attachment = new Attachment();
        attachment.setMessage(message);
        attachment.setOriginalFilename(file.getOriginalFilename());
        attachment.setMimeType(contentType);
        attachment.setSizeBytes(file.getSize());
        attachment.setStorageKey(storageKey);
        attachment.setCreatedBy(userId);
        attachment.setCreatedAt(Instant.now());

        Attachment saved = attachmentRepository.save(attachment);
        return AttachmentResponse.from(saved);
    }

    public AttachmentResponse from(Attachment a) {
        return AttachmentResponse.from(a);
    }

    public byte[] retrieve(UUID userId, String storageKey) {
        Attachment attachment = attachmentRepository.findByStorageKey(storageKey)
            .orElseThrow(() -> new IllegalArgumentException("Attachment not found"));

        Message message = attachment.getMessage();

        // Authorization: user must be the message sender (attachment owner) or a participant
        boolean hasAccess = messageService.userHasAccessToMessage(userId, message.getId());
        if (!hasAccess) {
            throw new SecurityException("Not authorized to view this attachment");
        }
        
        // Also allow the attachment creator to access their own attachments
        if (!attachment.getCreatedBy().equals(userId)) {
            throw new SecurityException("Not authorized to view this attachment");
        }
        if (!hasAccess) {
            throw new SecurityException("Not authorized to view this attachment");
        }

        Path filePath = storageRoot.resolve(storageKey);
        try {
            return Files.readAllBytes(filePath);
        } catch (Exception e) {
            throw new RuntimeException("File retrieval failed", e);
        }
    }

    public Optional<Attachment> findAttachment(String storageKey) {
        return attachmentRepository.findByStorageKey(storageKey);
    }

    public void delete(UUID userId, UUID attachmentId) {
        Attachment attachment = attachmentRepository.findById(attachmentId)
            .orElseThrow(() -> new IllegalArgumentException("Attachment not found"));

        if (!attachment.getCreatedBy().equals(userId)) {
            throw new SecurityException("Only the uploader can delete this attachment");
        }

        // Delete from storage
        Path filePath = storageRoot.resolve(attachment.getStorageKey());
        try {
            Files.deleteIfExists(filePath);
        } catch (Exception ignored) {
            // File may already be deleted
        }

        attachmentRepository.delete(attachment);
    }

    private String sanitizeFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return "file";
        }
        // Remove path separators and control characters
        return filename.replaceAll("[\\\\/:*?\"<>|\\x00-\\x1F]", "_");
    }
}