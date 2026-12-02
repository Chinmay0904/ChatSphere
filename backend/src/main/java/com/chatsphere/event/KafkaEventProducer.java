package com.chatsphere.event;

import org.springframework.stereotype.Service;
import java.util.UUID;

/**
 * Publishes domain events through the transactional outbox. The event is written to
 * the outbox table in the same transaction as the business change; the dispatcher
 * then relays it to Kafka after commit.
 */
@Service
public class KafkaEventProducer {

    private final OutboxService outboxService;

    public KafkaEventProducer(OutboxService outboxService) {
        this.outboxService = outboxService;
    }

    public void publishMessageCreated(UUID conversationId, UUID messageId, UUID senderId,
                                      String content, int recipientCount) {
        outboxService.writeEvent(
                "MESSAGE", messageId, "MESSAGE_CREATED",
                "chat.message.created",
                new MessageCreatedEvent(conversationId, messageId, senderId, content, recipientCount)
        );
    }

    public void publishMessageEdited(UUID conversationId, UUID messageId, UUID senderId,
                                     String content) {
        outboxService.writeEvent(
                "MESSAGE", messageId, "MESSAGE_EDITED",
                "chat.message.created",
                new MessageEditedEvent(conversationId, messageId, senderId, content)
        );
    }

    public void publishMessageDeleted(UUID conversationId, UUID messageId, UUID senderId) {
        outboxService.writeEvent(
                "MESSAGE", messageId, "MESSAGE_DELETED",
                "chat.message.created",
                new MessageDeletedEvent(conversationId, messageId, senderId)
        );
    }

    public void publishMessageDelivered(UUID conversationId, UUID messageId, UUID userId) {
        outboxService.writeEvent(
                "MESSAGE", messageId, "MESSAGE_DELIVERED",
                "chat.message.delivered",
                new MessageDeliveredEvent(conversationId, messageId, userId)
        );
    }

    public void publishMessageRead(UUID conversationId, UUID messageId, UUID userId) {
        outboxService.writeEvent(
                "MESSAGE", messageId, "MESSAGE_READ",
                "chat.message.read",
                new MessageReadEvent(conversationId, messageId, userId)
        );
    }

    public void publishConversationUpdated(UUID conversationId, String type, UUID actorId) {
        outboxService.writeEvent(
                "CONVERSATION", conversationId, "CONVERSATION_UPDATED",
                "chat.conversation.updated",
                new ConversationUpdatedEvent(conversationId, type, actorId)
        );
    }

    public void publishNotificationRequested(UUID userId, String type, String title,
                                            String body, UUID conversationId, UUID messageId) {
        outboxService.writeEvent(
                "NOTIFICATION", null, "NOTIFICATION_REQUESTED",
                "chat.notification.requested",
                new NotificationRequestedEvent(userId, type, title, body, conversationId, messageId)
        );
    }

    public void publishPresenceChanged(UUID userId, String status, int sessionCount) {
        outboxService.writeEvent(
                "PRESENCE", userId, "PRESENCE_CHANGED",
                "chat.user.presence",
                new PresenceChangedEvent(userId, status, sessionCount)
        );
    }

    // --- Event DTOs ---

    public record MessageCreatedEvent(UUID conversationId, UUID messageId, UUID senderId,
                                    String content, int recipientCount) {}

    public record MessageEditedEvent(UUID conversationId, UUID messageId, UUID senderId,
                                    String content) {}

    public record MessageDeletedEvent(UUID conversationId, UUID messageId, UUID senderId) {}

    public record MessageDeliveredEvent(UUID conversationId, UUID messageId, UUID userId) {}

    public record MessageReadEvent(UUID conversationId, UUID messageId, UUID userId) {}

    public record ConversationUpdatedEvent(UUID conversationId, String type, UUID actorId) {}

    public record NotificationRequestedEvent(UUID userId, String type, String title,
                                           String body, UUID conversationId, UUID messageId) {}

    public record PresenceChangedEvent(UUID userId, String status, int sessionCount) {}
}
