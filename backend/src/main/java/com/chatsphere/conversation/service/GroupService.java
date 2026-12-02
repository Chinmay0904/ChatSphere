package com.chatsphere.conversation.service;

import com.chatsphere.conversation.dto.AddMembersRequest;
import com.chatsphere.conversation.dto.ConversationMember;
import com.chatsphere.conversation.dto.ConversationResponse;
import com.chatsphere.conversation.dto.CreateGroupRequest;
import com.chatsphere.conversation.dto.GroupEventPayload;
import com.chatsphere.conversation.dto.UpdateGroupRequest;
import com.chatsphere.conversation.dto.UpdateMemberRoleRequest;
import com.chatsphere.conversation.entity.Conversation;
import com.chatsphere.conversation.entity.ConversationMembershipPeriod;
import com.chatsphere.conversation.entity.ConversationParticipant;
import com.chatsphere.conversation.repository.ConversationMembershipPeriodRepository;
import com.chatsphere.conversation.repository.ConversationParticipantRepository;
import com.chatsphere.conversation.repository.ConversationRepository;
import com.chatsphere.exception.BusinessRuleException;
import com.chatsphere.exception.ForbiddenException;
import com.chatsphere.exception.NotFoundException;
import com.chatsphere.message.repository.MessageRepository;
import com.chatsphere.realtime.RealtimePublisher;
import com.chatsphere.user.entity.User;
import com.chatsphere.user.repository.UserRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Group lifecycle and authorization.
 *
 * <p>conversation_participants is the active roster; every join/leave also writes a membership
 * period. Removal closes the period at the current message sequence, so historical reads are
 * bounded and future messages are inaccessible without deleting the audit trail.</p>
 */
@Service
public class GroupService {

    private final ConversationRepository conversationRepository;
    private final ConversationParticipantRepository participantRepository;
    private final ConversationMembershipPeriodRepository membershipRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final ConversationService conversationService;
    private final RealtimePublisher publisher;

    public GroupService(ConversationRepository conversationRepository,
                        ConversationParticipantRepository participantRepository,
                        ConversationMembershipPeriodRepository membershipRepository,
                        MessageRepository messageRepository,
                        UserRepository userRepository,
                        ConversationService conversationService,
                        RealtimePublisher publisher) {
        this.conversationRepository = conversationRepository;
        this.participantRepository = participantRepository;
        this.membershipRepository = membershipRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.conversationService = conversationService;
        this.publisher = publisher;
    }

    @Transactional
    public ConversationResponse create(UUID creatorId, CreateGroupRequest request) {
        Set<UUID> memberIds = new LinkedHashSet<>(request.memberIds());
        memberIds.remove(creatorId);

        if (memberIds.isEmpty()) {
            throw new BusinessRuleException("Select at least one other member.");
        }

        Conversation conversation = new Conversation();
        conversation.setType(Conversation.ConversationType.GROUP);
        conversation.setTitle(request.title().trim());
        conversation.setDescription(normalize(request.description()));
        conversation.setAvatarUrl(normalize(request.avatarUrl()));
        conversation.setCreatedBy(userRepository.getReferenceById(creatorId));
        conversation = conversationRepository.saveAndFlush(conversation);

        addParticipant(conversation, creatorId, ConversationParticipant.Role.ADMIN, 0);
        for (UUID memberId : memberIds) {
            User member = userRepository.findById(memberId)
                    .filter(candidate -> candidate.getAccountStatus() == User.AccountStatus.ACTIVE)
                    .orElseThrow(() -> new NotFoundException("User not found."));
            addParticipant(conversation, member.getId(), ConversationParticipant.Role.MEMBER, 0);
        }

        UUID conversationId = conversation.getId();
        List<String> usernames = participantRepository.findUsernamesByConversationId(conversationId);
        publisher.afterCommit(() -> publisher.publishGroupEvent(
                new GroupEventPayload(conversationId, "CREATED", creatorId, creatorId,
                        "Group created."), usernames));

        return conversationService.get(conversationId, creatorId);
    }

    @Transactional
    public ConversationResponse update(UUID conversationId, UUID actorId,
                                       UpdateGroupRequest request) {
        Conversation conversation = requireGroupForUpdate(conversationId);
        requireAdmin(conversationId, actorId);

        conversation.setTitle(request.title().trim());
        conversation.setDescription(normalize(request.description()));
        conversation.setAvatarUrl(normalize(request.avatarUrl()));

        notifyGroup(conversationId, "UPDATED", actorId, actorId, "Group details updated.");
        return conversationService.get(conversationId, actorId);
    }

    @Transactional
    public ConversationResponse addMembers(UUID conversationId, UUID actorId,
                                          AddMembersRequest request) {
        Conversation conversation = requireGroupForUpdate(conversationId);
        requireAdmin(conversationId, actorId);

        long joinedSequence = messageRepository.findMaxSequenceNumber(conversationId) + 1;
        int added = 0;

        for (UUID userId : new LinkedHashSet<>(request.userIds())) {
            if (userId.equals(actorId)
                    || participantRepository.existsByConversationIdAndUserId(conversationId, userId)) {
                continue;
            }

            User user = userRepository.findById(userId)
                    .filter(candidate -> candidate.getAccountStatus() == User.AccountStatus.ACTIVE)
                    .orElseThrow(() -> new NotFoundException("User not found."));

            addParticipant(conversation, user.getId(), ConversationParticipant.Role.MEMBER,
                    joinedSequence);
            added++;
        }

        if (added == 0) {
            throw new BusinessRuleException("No new members were selected.");
        }

        notifyGroup(conversationId, "MEMBERS_ADDED", actorId, null,
                added + (added == 1 ? " member added." : " members added."));
        return conversationService.get(conversationId, actorId);
    }

    @Transactional
    public void removeMember(UUID conversationId, UUID actorId, UUID targetUserId) {
        requireGroupForUpdate(conversationId);
        requireAdmin(conversationId, actorId);

        if (actorId.equals(targetUserId)) {
            throw new BusinessRuleException("Use Leave group to remove yourself.");
        }

        ConversationParticipant target = participantRepository
                .findMember(conversationId, targetUserId)
                .orElseThrow(() -> new NotFoundException("Group member not found."));

        if (target.getRole() == ConversationParticipant.Role.ADMIN
                && adminCount(conversationId) <= 1) {
            throw new BusinessRuleException(
                    "The last administrator cannot be removed. Promote another member first.");
        }

        List<String> recipients = participantRepository.findUsernamesByConversationId(conversationId);
        closeMembership(conversationId, targetUserId, actorId, "REMOVED");
        participantRepository.delete(target);

        publisher.afterCommit(() -> publisher.publishGroupEvent(
                new GroupEventPayload(conversationId, "REMOVED", actorId, targetUserId,
                        "A member was removed from the group."), recipients));
    }

    @Transactional
    public void changeRole(UUID conversationId, UUID actorId, UUID targetUserId,
                           UpdateMemberRoleRequest request) {
        requireGroupForUpdate(conversationId);
        requireAdmin(conversationId, actorId);

        ConversationParticipant.Role nextRole =
                ConversationParticipant.Role.valueOf(request.role());

        ConversationParticipant target = participantRepository
                .findMember(conversationId, targetUserId)
                .orElseThrow(() -> new NotFoundException("Group member not found."));

        if (target.getRole() == ConversationParticipant.Role.ADMIN
                && nextRole == ConversationParticipant.Role.MEMBER
                && adminCount(conversationId) <= 1) {
            throw new BusinessRuleException(
                    "The last administrator cannot be demoted. Promote another member first.");
        }

        target.setRole(nextRole);
        membershipRepository.updateOpenRole(conversationId, targetUserId, nextRole);

        notifyGroup(conversationId, "ROLE_CHANGED", actorId, targetUserId,
                nextRole == ConversationParticipant.Role.ADMIN
                        ? "A member was promoted to admin."
                        : "An admin was changed to member.");
    }

    @Transactional
    public void leave(UUID conversationId, UUID actorId) {
        requireGroupForUpdate(conversationId);

        ConversationParticipant member = participantRepository.findMember(conversationId, actorId)
                .orElseThrow(() -> new NotFoundException("Conversation not found."));

        if (member.getRole() == ConversationParticipant.Role.ADMIN
                && adminCount(conversationId) <= 1) {
            throw new BusinessRuleException(
                    "Transfer admin rights to another member before leaving the group.");
        }

        List<String> recipients = participantRepository.findUsernamesByConversationId(conversationId);
        closeMembership(conversationId, actorId, null, "LEFT");
        participantRepository.delete(member);

        publisher.afterCommit(() -> publisher.publishGroupEvent(
                new GroupEventPayload(conversationId, "LEFT", actorId, actorId,
                        "A member left the group."), recipients));
    }

    @Transactional(readOnly = true)
    public List<ConversationMember> members(UUID conversationId, UUID callerId) {
        conversationService.requireParticipant(conversationId, callerId);
        return participantRepository.findMembers(conversationId).stream()
                .map(participant -> new ConversationMember(
                        participant.getUser().getId(),
                        participant.getUser().getUsername(),
                        participant.getUser().getDisplayName(),
                        participant.getUser().getAvatarUrl(),
                        participant.getRole().name(),
                        participant.getJoinedAt()))
                .toList();
    }

    private void addParticipant(Conversation conversation, UUID userId,
                                ConversationParticipant.Role role, long joinedSequence) {
        ConversationParticipant participant = new ConversationParticipant();
        participant.setId(new ConversationParticipant.ParticipantId(
                conversation.getId(), userId));
        participant.setConversation(conversation);
        participant.setUser(userRepository.getReferenceById(userId));
        participant.setRole(role);
        participant.setJoinedAt(Instant.now());
        participantRepository.save(participant);

        ConversationMembershipPeriod period = new ConversationMembershipPeriod();
        period.setConversation(conversation);
        period.setUser(participant.getUser());
        period.setRole(role);
        period.setJoinedAt(participant.getJoinedAt());
        period.setJoinedSequence(joinedSequence);
        membershipRepository.save(period);
    }

    private void closeMembership(UUID conversationId, UUID userId, UUID removedBy, String reason) {
        ConversationMembershipPeriod period = membershipRepository
                .findFirstByConversationIdAndUserIdAndLeftAtIsNullOrderByJoinedAtDesc(
                        conversationId, userId)
                .orElseThrow(() -> new IllegalStateException("Open membership period not found."));

        membershipRepository.close(period.getId(), Instant.now(),
                messageRepository.findMaxSequenceNumber(conversationId),
                removedBy == null ? null : userRepository.getReferenceById(removedBy), reason);
    }

    private Conversation requireGroupForUpdate(UUID conversationId) {
        Conversation conversation = conversationRepository.findByIdForUpdate(conversationId)
                .orElseThrow(() -> new NotFoundException("Conversation not found."));

        if (conversation.getType() != Conversation.ConversationType.GROUP) {
            throw new BusinessRuleException("This operation is only available for groups.");
        }

        return conversation;
    }

    private ConversationParticipant requireAdmin(UUID conversationId, UUID userId) {
        ConversationParticipant participant = participantRepository
                .findMember(conversationId, userId)
                .orElseThrow(() -> new NotFoundException("Conversation not found."));

        if (participant.getRole() != ConversationParticipant.Role.ADMIN
                && participant.getRole() != ConversationParticipant.Role.OWNER) {
            throw new ForbiddenException("Only group admins can perform this action.");
        }

        return participant;
    }

    private long adminCount(UUID conversationId) {
        return participantRepository.countByConversationIdAndRole(
                conversationId, ConversationParticipant.Role.ADMIN)
                + participantRepository.countByConversationIdAndRole(
                conversationId, ConversationParticipant.Role.OWNER);
    }

    private void notifyGroup(UUID conversationId, String action, UUID actorId, UUID targetId,
                             String message) {
        List<String> usernames = new ArrayList<>(
                participantRepository.findUsernamesByConversationId(conversationId));
        publisher.afterCommit(() -> publisher.publishGroupEvent(
                new GroupEventPayload(conversationId, action, actorId, targetId, message),
                usernames));
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
