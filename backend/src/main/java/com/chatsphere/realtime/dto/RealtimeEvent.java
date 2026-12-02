package com.chatsphere.realtime.dto;

import com.chatsphere.conversation.dto.GroupEventPayload;
import com.chatsphere.message.dto.MessageResponse;
import java.time.Instant;
import java.util.UUID;

/**
 * One envelope for all server events. {@code eventId} identifies the transport event;
 * {@code message.id} and {@code message.clientMessageId} identify the durable message, which is
 * what clients deduplicate on.
 */
public record RealtimeEvent(
        UUID eventId,
        String type,
        Instant timestamp,
        MessageResponse message,
        TypingEvent typing,
        ReceiptEvent receipt,
        PresenceEvent presence,
        GroupEventPayload group,
        RealtimeError error
) {

    public static RealtimeEvent message(MessageResponse message) {
        return new RealtimeEvent(UUID.randomUUID(), "MESSAGE_CREATED", Instant.now(),
                message, null, null, null, null, null);
    }

    public static RealtimeEvent typing(TypingEvent typing) {
        return new RealtimeEvent(UUID.randomUUID(), typing.typing() ? "TYPING_STARTED"
                : "TYPING_STOPPED", Instant.now(), null, typing, null, null, null, null);
    }

    public static RealtimeEvent receipt(ReceiptEvent receipt) {
        return new RealtimeEvent(UUID.randomUUID(), "RECEIPT", Instant.now(),
                null, null, receipt, null, null, null);
    }

    public static RealtimeEvent presence(PresenceEvent presence) {
        return new RealtimeEvent(UUID.randomUUID(), "PRESENCE", Instant.now(),
                null, null, null, presence, null, null);
    }

    public static RealtimeEvent group(GroupEventPayload group) {
        return new RealtimeEvent(UUID.randomUUID(), "GROUP_UPDATED", Instant.now(),
                null, null, null, null, group, null);
    }

    public static RealtimeEvent error(RealtimeError error) {
        return new RealtimeEvent(UUID.randomUUID(), "ERROR", Instant.now(),
                null, null, null, null, null, error);
    }
}
