package com.chatsphere.message.dto;

import com.chatsphere.message.entity.Message;
import com.chatsphere.user.dto.UserSummary;
import java.time.Instant;
import java.util.UUID;

/** A persisted message. Status is derived from recipient receipts: SENT, DELIVERED or READ. */
public record MessageResponse(
    UUID id,
    UUID conversationId,
    UserSummary sender,
    UUID clientMessageId,
    Long sequenceNumber,
    String type,
    String content,
    Instant editedAt,
    Instant deletedAt,
    Instant createdAt,
    String status,
    int deliveredCount,
    int readCount,
    int recipientCount
) {
    public static MessageResponse from(Message message) {
        UserSummary sender = message.getSender() == null
                ? null
                : new UserSummary(
                        message.getSender().getId(),
                        message.getSender().getUsername(),
                        message.getSender().getDisplayName(),
                        message.getSender().getAvatarUrl());

        return new MessageResponse(
                message.getId(),
                message.getConversation() != null ? message.getConversation().getId() : null,
                sender,
                message.getClientMessageId(),
                message.getSequenceNumber(),
                message.getType() == null ? "TEXT" : message.getType().name(),
                message.getContent(),
                message.getEditedAt(),
                message.getDeletedAt(),
                message.getCreatedAt(),
                "SENT",
                0,
                0,
                0);
    }

    /** Applies per-recipient receipt counts and derives the sender-visible status. */
    public MessageResponse withReceipts(int delivered, int read, int recipients) {
        String state = recipients > 0 && read >= recipients
                ? "READ"
                : recipients > 0 && delivered >= recipients ? "DELIVERED" : "SENT";

        return new MessageResponse(id, conversationId, sender, clientMessageId, sequenceNumber,
                type, content, editedAt, deletedAt, createdAt, state, delivered, read, recipients);
    }
}