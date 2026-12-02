package com.chatsphere.conversation.dto;

import java.util.UUID;

/**
 * Membership changes are sent to every active participant's private queue. A removed member also
 * receives the event so their client can drop the thread immediately.
 */
public record GroupEventPayload(
        UUID conversationId,
        String action,
        UUID actorId,
        UUID targetUserId,
        String message
) {
}
