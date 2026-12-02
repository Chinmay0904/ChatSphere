package com.chatsphere.realtime.receipt;

import com.chatsphere.conversation.repository.ConversationParticipantRepository;
import com.chatsphere.conversation.service.ConversationService;
import com.chatsphere.message.entity.Message;
import com.chatsphere.message.repository.MessageReceiptRepository;
import com.chatsphere.message.repository.MessageRepository;
import com.chatsphere.message.repository.ReceiptSummaryView;
import com.chatsphere.realtime.dto.ReceiptEvent;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A receipt acknowledgement applies to every message up to a sequence. The database work is one
 * set-based upsert inside a transaction, and the caller broadcasts only after it commits.
 */
@Service
public class ReceiptService {

    private final MessageReceiptRepository receiptRepository;
    private final MessageRepository messageRepository;
    private final ConversationParticipantRepository participantRepository;
    private final ConversationService conversationService;

    public ReceiptService(MessageReceiptRepository receiptRepository,
                          MessageRepository messageRepository,
                          ConversationParticipantRepository participantRepository,
                          ConversationService conversationService) {
        this.receiptRepository = receiptRepository;
        this.messageRepository = messageRepository;
        this.participantRepository = participantRepository;
        this.conversationService = conversationService;
    }

    @Transactional
    public ReceiptEvent markDelivered(UUID conversationId, UUID userId, long upToSequence) {
        return acknowledge(conversationId, userId, upToSequence, false);
    }

    @Transactional
    public ReceiptEvent markRead(UUID conversationId, UUID userId, long upToSequence) {
        return acknowledge(conversationId, userId, upToSequence, true);
    }

    private ReceiptEvent acknowledge(UUID conversationId, UUID userId, long upToSequence,
                                     boolean read) {
        conversationService.requireParticipant(conversationId, userId);

        long maxSequence = messageRepository.findMaxSequenceNumber(conversationId);
        long bounded = Math.min(upToSequence, maxSequence);
        if (bounded <= 0) {
            return null;
        }

        if (read) {
            receiptRepository.markRead(conversationId, userId, bounded);
            Instant readAt = messageRepository.findCreatedAtBySequence(conversationId, bounded)
                    .orElseGet(Instant::now);
            participantRepository.markRead(conversationId, userId, readAt);
        } else {
            receiptRepository.markDelivered(conversationId, userId, bounded);
        }

        Message message = messageRepository
                .findByConversationIdAndSequenceNumber(conversationId, bounded)
                .orElse(null);
        int recipientCount = message == null ? 0 : message.getRecipientCount();
        int delivered = 0;
        int readCount = 0;

        if (message != null) {
            List<ReceiptSummaryView> summaries = receiptRepository.summarize(
                    List.of(message.getId()));
            if (!summaries.isEmpty()) {
                delivered = (int) summaries.get(0).getDeliveredCount();
                readCount = (int) summaries.get(0).getReadCount();
            }
        }

        return new ReceiptEvent(conversationId, message == null ? null : message.getId(), userId,
                bounded, read ? "READ" : "DELIVERED", delivered, readCount, recipientCount,
                Instant.now());
    }
}
