package com.chatsphere.reply.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.chatsphere.message.entity.Message;

@Entity
@Table(name = "reply_references", indexes = {
    @Index(name = "ix_reply_references_message", columnList = "message_id"),
    @Index(name = "ix_reply_references_original", columnList = "original_message_id")
})
public class ReplyReference {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "message_id", nullable = false)
    private Message message;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "original_message_id", nullable = false)
    private Message originalMessage;

    @Column(name = "quoted_preview", nullable = false, length = 500)
    private String quotedPreview;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Message getMessage() { return message; }
    public void setMessage(Message message) { this.message = message; }

    public Message getOriginalMessage() { return originalMessage; }
    public void setOriginalMessage(Message originalMessage) { this.originalMessage = originalMessage; }

    public String getQuotedPreview() { return quotedPreview; }
    public void setQuotedPreview(String quotedPreview) { this.quotedPreview = quotedPreview; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}