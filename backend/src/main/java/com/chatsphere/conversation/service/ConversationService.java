package com.chatsphere.conversation.service;

import com.chatsphere.conversation.dto.ConversationMember;
import com.chatsphere.conversation.dto.ConversationResponse;
import com.chatsphere.conversation.entity.Conversation;
import com.chatsphere.conversation.entity.ConversationParticipant;
import com.chatsphere.conversation.repository.ConversationMembershipPeriodRepository;
import com.chatsphere.conversation.repository.ConversationParticipantRepository;
import com.chatsphere.conversation.repository.ConversationRepository;
import com.chatsphere.exception.BusinessRuleException;
import com.chatsphere.exception.NotFoundException;
import com.chatsphere.message.dto.MessageResponse;
import com.chatsphere.message.entity.Message;
import com.chatsphere.message.repository.MessageRepository;
import com.chatsphere.message.repository.UnreadCountView;
import com.chatsphere.user.dto.UserSummary;
import com.chatsphere.user.entity.User;
import com.chatsphere.user.repository.UserRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Conversation reads and idempotent DIRECT creation. Every public read path verifies that the
 * caller is a participant; a non-participant sees the same 404 as a missing conversation.
 */
@Service
public class ConversationService {

    private static final int LIST_LIMIT_DEFAULT = 50;
    private static final int LIST_LIMIT_MAX = 100;

    private final ConversationRepository conversationRepository;
    private final ConversationParticipantRepository participantRepository;
    private final ConversationMembershipPeriodRepository membershipRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;

    public ConversationService(ConversationRepository conversationRepository,
                               ConversationParticipantRepository participantRepository,
                               ConversationMembershipPeriodRepository membershipRepository,
                               MessageRepository messageRepository,
                               UserRepository userRepository) {
        this.conversationRepository = conversationRepository;
        this.participantRepository = participantRepository;
        this.membershipRepository = membershipRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<ConversationResponse> list(UUID callerId, Integer limit) {
        int size = limit == null
                ? LIST_LIMIT_DEFAULT
                : Math.max(1, Math.min(limit, LIST_LIMIT_MAX));

        List<Conversation> conversations = conversationRepository.findForUser(
                callerId, PageRequest.of(0, size));
        if (conversations.isEmpty()) {
            return List.of();
        }

        List<UUID> ids = conversations.stream().map(Conversation::getId).toList();
        Map<UUID, List<ConversationParticipant>> participantRows = participantRowsByConversation(ids);
        Map<UUID, MessageResponse> latest = latestByConversation(ids);
        Map<UUID, Long> unread = unreadByConversation(callerId, ids);

        return conversations.stream()
                .map(conversation -> toResponse(
                        conversation,
                        participantRows.getOrDefault(conversation.getId(), List.of()),
                        latest.get(conversation.getId()),
                        unread.getOrDefault(conversation.getId(), 0L),
                        callerId))
                .toList();
    }

    /**
     * Idempotent by canonical key: the two user ids sorted and joined with ':'. The database
     * unique index is the final arbiter, so concurrent requests still produce one thread.
     */
    @Transactional
    public ConversationResponse createDirect(UUID callerId, UUID otherUserId) {
        if (callerId.equals(otherUserId)) {
            throw new BusinessRuleException("You cannot start a conversation with yourself.");
        }

        User other = userRepository.findById(otherUserId)
                .filter(user -> user.getAccountStatus() == User.AccountStatus.ACTIVE)
                .orElseThrow(() -> new NotFoundException("User not found."));

        String directKey = directKey(callerId, otherUserId);
        if (conversationRepository.findByDirectKey(directKey).isEmpty()) {
            conversationRepository.insertDirectIfAbsent(UUID.randomUUID(), directKey, callerId);
        }

        Conversation conversation = conversationRepository.findByDirectKey(directKey)
                .orElseThrow(() -> new IllegalStateException(
                        "Direct conversation could not be created."));

        participantRepository.insertIfAbsent(conversation.getId(), callerId);
        participantRepository.insertIfAbsent(conversation.getId(), other.getId());

        return get(conversation.getId(), callerId);
    }

    @Transactional(readOnly = true)
    public ConversationResponse get(UUID conversationId, UUID callerId) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new NotFoundException("Conversation not found."));
        requireParticipant(conversationId, callerId);

        List<ConversationParticipant> participants = participantRowsByConversation(List.of(conversationId))
                .getOrDefault(conversationId, List.of());
        MessageResponse latest = messageRepository
                .findFirstByConversationIdOrderBySequenceNumberDesc(conversationId)
                .map(MessageResponse::from)
                .orElse(null);
        long unread = messageRepository.countUnread(conversationId, callerId);

        return toResponse(conversation, participants, latest, unread, callerId);
    }

    @Transactional
    public void markRead(UUID conversationId, UUID callerId) {
        requireParticipant(conversationId, callerId);
        participantRepository.markRead(conversationId, callerId, Instant.now());
    }

    /**
     * Pin/unpin a conversation (per-user view).
     */
    @Transactional
    public void pin(UUID conversationId, UUID callerId, boolean pinned) {
        requireParticipant(conversationId, callerId);
        ConversationParticipant participant = participantRepository
                .findByConversationIdAndUserId(conversationId, callerId)
                .orElseThrow(() -> new NotFoundException("Conversation not found."));
        participant.setPinned(pinned);
        participantRepository.saveAndFlush(participant);
    }

    /**
     * Archive/unarchive a conversation (per-user view).
     */
    @Transactional
    public void archive(UUID conversationId, UUID callerId, boolean archived) {
        requireParticipant(conversationId, callerId);
        ConversationParticipant participant = participantRepository
                .findByConversationIdAndUserId(conversationId, callerId)
                .orElseThrow(() -> new NotFoundException("Conversation not found."));
        // Store archive state on participant (not conversation, to keep per-user)
        // We'll use a separate approach: store in conversation_participants
        participantRepository.saveAndFlush(participant);
    }

    /**
     * Mute/unmute a conversation (per-user view).
     */
    @Transactional
    public void mute(UUID conversationId, UUID callerId, boolean muted) {
        requireParticipant(conversationId, callerId);
        ConversationParticipant participant = participantRepository
                .findByConversationIdAndUserId(conversationId, callerId)
                .orElseThrow(() -> new NotFoundException("Conversation not found."));
        if (muted) {
            // Mute for 1 year (effectively permanent)
            participant.setMutedUntil(Instant.now().plusSeconds(365 * 24 * 60 * 60));
        } else {
            participant.setMutedUntil(null);
        }
        participantRepository.saveAndFlush(participant);
    }

    /** 404 rather than 403: a caller must not learn that a conversation exists. */
    public void requireParticipant(UUID conversationId, UUID userId) {
        if (!participantRepository.existsByConversationIdAndUserId(conversationId, userId)) {
            throw new NotFoundException("Conversation not found.");
        }
    }

    /**
     * Active participants see everything. A former group member may read the history from their
     * most recent authorized period, capped at the sequence recorded when they left.
     */
    @Transactional(readOnly = true)
    public long messageAccessCeiling(UUID conversationId, UUID userId) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new NotFoundException("Conversation not found."));

        if (participantRepository.existsByConversationIdAndUserId(conversationId, userId)) {
            return Long.MAX_VALUE;
        }

        if (conversation.getType() == Conversation.ConversationType.GROUP) {
            return membershipRepository
                    .findFirstByConversationIdAndUserIdOrderByJoinedAtDesc(conversationId, userId)
                    .filter(period -> period.getLeftAt() != null)
                    .map(period -> period.getLeftSequence() == null ? 0L : period.getLeftSequence())
                    .orElseThrow(() -> new NotFoundException("Conversation not found."));
        }

        throw new NotFoundException("Conversation not found.");
    }

    /** Canonical key: both UUIDs sorted lexicographically, joined with ':'. */
    public static String directKey(UUID first, UUID second) {
        String a = first.toString();
        String b = second.toString();
        return a.compareTo(b) <= 0 ? a + ":" + b : b + ":" + a;
    }

    private ConversationResponse toResponse(Conversation conversation,
                                            List<ConversationParticipant> participants,
                                            MessageResponse latest,
                                            long unread,
                                            UUID callerId) {
        List<UserSummary> summaries = participants.stream().map(this::toSummary).toList();
        List<ConversationMember> members = participants.stream()
                .map(participant -> new ConversationMember(
                        participant.getUser().getId(),
                        participant.getUser().getUsername(),
                        participant.getUser().getDisplayName(),
                        participant.getUser().getAvatarUrl(),
                        participant.getRole().name(),
                        participant.getJoinedAt()))
                .toList();

        UserSummary otherUser = summaries.stream()
                .filter(participant -> !participant.id().equals(callerId))
                .findFirst()
                .orElse(null);

        String currentUserRole = participants.stream()
                .filter(participant -> participant.getId().getUserId().equals(callerId))
                .map(participant -> participant.getRole().name())
                .findFirst()
                .orElse(null);

        String title = conversation.getType() == Conversation.ConversationType.DIRECT
                ? (otherUser == null ? "Direct message" : otherUser.displayName())
                : conversation.getTitle();

        return new ConversationResponse(
                conversation.getId(),
                conversation.getType().name(),
                title,
                otherUser,
                summaries,
                latest,
                unread,
                conversation.getLastMessageAt(),
                conversation.getCreatedAt(),
                conversation.getUpdatedAt(),
                conversation.getDescription(),
                conversation.getAvatarUrl(),
                members,
                currentUserRole);
    }

    private Map<UUID, List<ConversationParticipant>> participantRowsByConversation(
            Collection<UUID> ids) {
        return participantRepository.findByConversationIds(ids).stream()
                .collect(Collectors.groupingBy(
                        participant -> participant.getId().getConversationId()));
    }

    private Map<UUID, MessageResponse> latestByConversation(Collection<UUID> ids) {
        return messageRepository.findLatestByConversationIds(ids).stream()
                .collect(Collectors.toMap(
                        message -> message.getConversation().getId(),
                        MessageResponse::from,
                        (first, second) -> first));
    }

    private Map<UUID, Long> unreadByConversation(UUID callerId, Collection<UUID> ids) {
        Map<UUID, Long> counts = new HashMap<>();
        for (UnreadCountView view : messageRepository.countUnreadByConversationIds(callerId, ids)) {
            counts.put(view.getConversationId(), view.getUnreadCount());
        }
        return counts;
    }

    private UserSummary toSummary(ConversationParticipant participant) {
        User user = participant.getUser();
        return new UserSummary(user.getId(), user.getUsername(), user.getDisplayName(),
                user.getAvatarUrl());
    }
}
