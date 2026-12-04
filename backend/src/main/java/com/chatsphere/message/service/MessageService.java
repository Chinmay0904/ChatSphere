package com.chatsphere.message.service;

import com.chatsphere.block.repository.BlockRepository;
import com.chatsphere.common.dto.PageResponse;
import com.chatsphere.conversation.entity.Conversation;
import com.chatsphere.conversation.repository.ConversationParticipantRepository;
import com.chatsphere.conversation.repository.ConversationRepository;
import com.chatsphere.conversation.service.ConversationService;
import com.chatsphere.exception.BusinessRuleException;
import com.chatsphere.exception.ConflictException;
import com.chatsphere.exception.NotFoundException;
import com.chatsphere.message.dto.MessageResponse;
import com.chatsphere.message.dto.SendMessageRequest;
import com.chatsphere.message.dto.EditMessageRequest;
import com.chatsphere.message.entity.Message;
import com.chatsphere.message.repository.MessageReceiptRepository;
import com.chatsphere.message.repository.MessageRepository;
import com.chatsphere.message.repository.ReceiptSummaryView;
import com.chatsphere.user.repository.UserRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Message persistence and history.
 *
 * <p>Ordering never depends on a client clock: the conversation row is locked for the duration
 * of a send and the next sequence number is derived from MAX(sequence_number) in the same
 * transaction, with a unique constraint as the backstop.</p>
 */
@Service
public class MessageService {

    private static final int PAGE_LIMIT_DEFAULT = 50;
    private static final int PAGE_LIMIT_MAX = 100;

    private final MessageRepository messageRepository;
    private final ConversationRepository conversationRepository;
    private final ConversationParticipantRepository participantRepository;
    private final ConversationService conversationService;
    private final UserRepository userRepository;
    private final MessageReceiptRepository receiptRepository;
    private final BlockRepository blockRepository;
    private final com.chatsphere.event.KafkaEventProducer eventProducer;

    public MessageService(MessageRepository messageRepository,
                          ConversationRepository conversationRepository,
                          ConversationParticipantRepository participantRepository,
                          ConversationService conversationService,
                          UserRepository userRepository,
                          MessageReceiptRepository receiptRepository,
                          BlockRepository blockRepository,
                          com.chatsphere.event.KafkaEventProducer eventProducer) {
        this.messageRepository = messageRepository;
        this.conversationRepository = conversationRepository;
        this.participantRepository = participantRepository;
        this.conversationService = conversationService;
        this.userRepository = userRepository;
        this.receiptRepository = receiptRepository;
        this.blockRepository = blockRepository;
        this.eventProducer = eventProducer;
    }

    /**
     * Stores a text message, or returns the existing row when the same client id is retried.
     * The response is only produced after the insert has been flushed inside the transaction.
     */
    @Transactional
    public MessageResponse send(UUID conversationId, UUID senderId, SendMessageRequest request) {
        if (!request.isText()) {
            throw new BusinessRuleException("Only text messages are supported in this phase.");
        }

        Conversation conversation = conversationRepository.findByIdForUpdate(conversationId)
                .orElseThrow(() -> new NotFoundException("Conversation not found."));
        conversationService.requireParticipant(conversationId, senderId);

        // Blocking is symmetric for direct threads: neither side can send until it is lifted.
        if (conversation.getType() == Conversation.ConversationType.DIRECT) {
            UUID otherId = participantRepository.findUserIdsByConversationId(conversationId).stream()
                    .filter(id -> !id.equals(senderId))
                    .findFirst()
                    .orElse(null);
            if (otherId != null
                    && (blockRepository.existsByBlockerIdAndBlockedUserId(otherId, senderId)
                        || blockRepository.existsByBlockerIdAndBlockedUserId(senderId, otherId))) {
                throw new BusinessRuleException(
                        "This conversation is blocked. Unblock the contact to send messages.");
            }
        }

        Optional<Message> existing = messageRepository
                .findBySenderIdAndClientMessageId(senderId, request.clientMessageId());
        if (existing.isPresent()) {
            if (!existing.get().getConversation().getId().equals(conversationId)) {
                throw new ConflictException("clientMessageId",
                        "This message id was already used in another conversation.");
            }
            Message stored = existing.get();
            Map<UUID, ReceiptSummaryView> summaries = receiptSummaries(List.of(stored));
            return toResponse(stored, summaries);
        }

        int recipients = recipientCount(conversationId);
        long nextSequence = messageRepository.findMaxSequenceNumber(conversationId) + 1;

        Message message = new Message();
        message.setConversation(conversation);
        message.setSender(userRepository.getReferenceById(senderId));
        message.setClientMessageId(request.clientMessageId());
        message.setType(Message.MessageType.TEXT);
        message.setContent(request.content().trim());
        message.setSequenceNumber(nextSequence);
        message.setRecipientCount(recipients);
        message.setCreatedAt(Instant.now());

        Message saved = messageRepository.saveAndFlush(message);

        // Denormalised ordering key for the conversation list, updated in the same transaction.
        conversation.setLastMessageAt(saved.getCreatedAt());
        participantRepository.markRead(conversationId, senderId, saved.getCreatedAt());

        // Publish message.created event through the transactional outbox.
        eventProducer.publishMessageCreated(conversationId, saved.getId(), senderId,
                saved.getContent(), recipients);

        // No receipt rows exist yet: SENT is the truthful state until a recipient acknowledges.
        return MessageResponse.from(saved).withReceipts(0, 0, recipients);
    }

    /**
     * Edits the user's own message. Only the sender may edit.
     */
    @Transactional
    public MessageResponse edit(UUID conversationId, UUID senderId, UUID messageId, EditMessageRequest request) {
        conversationService.requireParticipant(conversationId, senderId);

        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new NotFoundException("Message not found."));

        if (!message.getConversation().getId().equals(conversationId)) {
            throw new NotFoundException("Message not found.");
        }

        if (message.getSender() == null || !message.getSender().getId().equals(senderId)) {
            throw new BusinessRuleException("You can only edit your own messages.");
        }

        // Prevent editing already deleted messages
        if (message.getDeletedAt() != null) {
            throw new BusinessRuleException("Cannot edit a deleted message.");
        }

        message.setContent(request.content().trim());
        message.setEditedAt(Instant.now());
        Message saved = messageRepository.saveAndFlush(message);

        // Publish message.edited event through the transactional outbox.
        eventProducer.publishMessageEdited(conversationId, saved.getId(), senderId,
                saved.getContent());

        return MessageResponse.from(saved).withReceipts(0, 0, message.getRecipientCount());
    }

    /**
     * Soft-deletes the user's own message.
     */
    @Transactional
    public void delete(UUID conversationId, UUID senderId, UUID messageId) {
        conversationService.requireParticipant(conversationId, senderId);

        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new NotFoundException("Message not found."));

        if (!message.getConversation().getId().equals(conversationId)) {
            throw new NotFoundException("Message not found.");
        }

        if (message.getSender() == null || !message.getSender().getId().equals(senderId)) {
            throw new BusinessRuleException("You can only delete your own messages.");
        }

        // Prevent double-deletion
        if (message.getDeletedAt() != null) {
            return;
        }

        message.setDeletedAt(Instant.now());
        Message saved = messageRepository.saveAndFlush(message);

        // Publish message.deleted event through the transactional outbox.
        eventProducer.publishMessageDeleted(conversationId, saved.getId(), senderId);
    }

    /**
     * Search messages within a conversation using PostgreSQL full-text search.
     */
    @Transactional(readOnly = true)
    public PageResponse<MessageResponse> search(UUID conversationId, UUID callerId,
                                                String query, Long beforeSeq, Integer limit) {
        conversationService.requireParticipant(conversationId, callerId);

        int size = limit == null
                ? PAGE_LIMIT_DEFAULT
                : Math.max(1, Math.min(limit, PAGE_LIMIT_MAX));

        List<Message> rows = messageRepository.searchMessages(conversationId, query, size);

        Map<UUID, ReceiptSummaryView> summaries = receiptSummaries(rows);
        List<MessageResponse> items = rows.stream()
                .map(row -> toResponse(row, summaries))
                .toList();

        return new PageResponse<>(items, null, false);
    }

    /**
     * Newest-first keyset read, returned oldest-to-newest for rendering. {@code nextCursor} is
     * the sequence of the oldest item in this page, ready to be passed back as {@code beforeSeq}.
     */
    @Transactional(readOnly = true)
    public PageResponse<MessageResponse> history(UUID conversationId, UUID callerId,
                                                 Long beforeSeq, Integer limit) {
        long accessCeiling = conversationService.messageAccessCeiling(conversationId, callerId);

        int size = limit == null
                ? PAGE_LIMIT_DEFAULT
                : Math.max(1, Math.min(limit, PAGE_LIMIT_MAX));
        long upperBound = accessCeiling == Long.MAX_VALUE ? Long.MAX_VALUE : accessCeiling + 1;
        long cursor = beforeSeq == null ? upperBound : Math.min(beforeSeq, upperBound);

        List<Message> rows = new ArrayList<>(messageRepository.findPageBefore(
                conversationId, cursor, accessCeiling, PageRequest.of(0, size + 1)));

        boolean hasMore = rows.size() > size;
        if (hasMore) {
            rows = new ArrayList<>(rows.subList(0, size));
        }

        String nextCursor = hasMore && !rows.isEmpty()
                ? String.valueOf(rows.get(rows.size() - 1).getSequenceNumber())
                : null;

        Collections.reverse(rows);

        Map<UUID, ReceiptSummaryView> summaries = receiptSummaries(rows);
        List<MessageResponse> items = rows.stream()
                .map(row -> toResponse(row, summaries))
                .toList();

        return new PageResponse<>(items, nextCursor, hasMore);
    }

    /**
     * Receipt counts are loaded in one grouped query. Only senders display the result, but the
     * summary is safe to include for every message.
     */
    private Map<UUID, ReceiptSummaryView> receiptSummaries(List<Message> rows) {
        if (rows.isEmpty()) {
            return Map.of();
        }
        return receiptRepository.summarize(rows.stream().map(Message::getId).toList()).stream()
                .collect(Collectors.toMap(ReceiptSummaryView::getMessageId, Function.identity()));
    }

    private MessageResponse toResponse(Message message,
                                       Map<UUID, ReceiptSummaryView> summaries) {
        ReceiptSummaryView summary = summaries.get(message.getId());
        int delivered = summary == null ? 0 : (int) summary.getDeliveredCount();
        int read = summary == null ? 0 : (int) summary.getReadCount();
        return MessageResponse.from(message)
                .withReceipts(delivered, read, message.getRecipientCount());
    }

    private int recipientCount(UUID conversationId) {
        return (int) Math.max(0, participantRepository.countByConversationId(conversationId) - 1);
    }

    public boolean userHasAccessToMessage(UUID userId, UUID messageId) {
        return messageRepository.findById(messageId).map(message -> {
            UUID conversationId = message.getConversation() != null
                    ? message.getConversation().getId() : null;
            if (conversationId == null) {
                return false;
            }
            // Sender check first: it needs no extra query and covers a just-sent message even
            // before the participant row is visible to this transaction.
            if (message.getSender() != null && message.getSender().getId().equals(userId)) {
                return true;
            }
            return participantRepository.existsByConversationIdAndUserId(conversationId, userId);
        }).orElse(false);
    }

    public Message getReferenceById(UUID messageId) {
        return messageRepository.getReferenceById(messageId);
    }

    public Optional<Message> getMessageById(UUID messageId) {
        return messageRepository.findById(messageId);
    }

    public String getMessageContent(UUID messageId) {
        return messageRepository.findById(messageId).map(Message::getContent).orElse(null);
    }
}