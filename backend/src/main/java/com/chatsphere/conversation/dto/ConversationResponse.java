package com.chatsphere.conversation.dto;

import com.chatsphere.message.dto.MessageResponse;
import com.chatsphere.user.dto.UserSummary;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Conversation projection for the caller. {@code otherUser} is populated for DIRECT threads so
 * the client never has to infer the counterpart from a member list.
 */
public record ConversationResponse(
        UUID id,
        String type,
        String title,
        UserSummary otherUser,
        List<UserSummary> participants,
        MessageResponse lastMessage,
        long unreadCount,
        Instant lastMessageAt,
        Instant createdAt,
        Instant updatedAt,
        String description,
        String avatarUrl,
        List<ConversationMember> members,
        String currentUserRole
) {
}
