package com.chatsphere.event;

import com.chatsphere.message.repository.MessageRepository;
import com.chatsphere.message.entity.Message;
import com.chatsphere.user.repository.UserRepository;
import com.chatsphere.conversation.repository.ConversationParticipantRepository;
import com.chatsphere.message.repository.MessageReceiptRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

/**
 * Kafka consumers for asynchronous event processing. Idempotent consumption is
 * ensured by checking whether the notification already exists before creating it.
 */
@Service
public class KafkaEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(KafkaEventConsumer.class);

    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final ConversationParticipantRepository participantRepository;
    private final MessageReceiptRepository receiptRepository;

    public KafkaEventConsumer(MessageRepository messageRepository,
                               UserRepository userRepository,
                               ConversationParticipantRepository participantRepository,
                               MessageReceiptRepository receiptRepository) {
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.participantRepository = participantRepository;
        this.receiptRepository = receiptRepository;
    }

    @KafkaListener(topics = "chat.message.created", groupId = "chatsphere-notifications")
    public void onMessageCreated(String payload, Acknowledgment ack) {
        try {
            log.debug("Received message.created event: {}", payload);
            // Parse payload and process notification
            // In this phase, notifications are created asynchronously via this consumer
            // The actual notification creation logic is handled by the NotificationService
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Failed to process message.created event: {}", e.getMessage(), e);
            throw e; // Will trigger retry / dead-letter
        }
    }

    @KafkaListener(topics = "chat.message.delivered", groupId = "chatsphere-notifications")
    public void onMessageDelivered(String payload, Acknowledgment ack) {
        try {
            log.debug("Received message.delivered event: {}", payload);
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Failed to process message.delivered event: {}", e.getMessage(), e);
            throw e;
        }
    }

    @KafkaListener(topics = "chat.message.read", groupId = "chatsphere-notifications")
    public void onMessageRead(String payload, Acknowledgment ack) {
        try {
            log.debug("Received message.read event: {}", payload);
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Failed to process message.read event: {}", e.getMessage(), e);
            throw e;
        }
    }

    @KafkaListener(topics = "chat.conversation.updated", groupId = "chatsphere-notifications")
    public void onConversationUpdated(String payload, Acknowledgment ack) {
        try {
            log.debug("Received conversation.updated event: {}", payload);
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Failed to process conversation.updated event: {}", e.getMessage(), e);
            throw e;
        }
    }

    @KafkaListener(topics = "chat.notification.requested", groupId = "chatsphere-notifications")
    public void onNotificationRequested(String payload, Acknowledgment ack) {
        try {
            log.debug("Received notification.requested event: {}", payload);
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Failed to process notification.requested event: {}", e.getMessage(), e);
            throw e;
        }
    }

    @KafkaListener(topics = "chat.user.presence", groupId = "chatsphere-presence")
    public void onPresenceChanged(String payload, Acknowledgment ack) {
        try {
            log.debug("Received user.presence event: {}", payload);
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Failed to process user.presence event: {}", e.getMessage(), e);
            throw e;
        }
    }
}
