package com.chatsphere.realtime;

import com.chatsphere.conversation.dto.GroupEventPayload;
import com.chatsphere.conversation.repository.ConversationParticipantRepository;
import com.chatsphere.message.dto.MessageResponse;
import com.chatsphere.realtime.dto.PresenceEvent;
import com.chatsphere.realtime.dto.RealtimeError;
import com.chatsphere.realtime.dto.RealtimeEvent;
import com.chatsphere.realtime.dto.ReceiptEvent;
import com.chatsphere.realtime.dto.TypingEvent;
import java.util.List;
import java.util.UUID;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * All server-to-client fan-out.
 *
 * <p>Sensitive conversation events are delivered only to the private queue of each currently
 * active participant. A removed member's stale conversation-topic subscription receives nothing,
 * which makes membership revocation effective immediately without relying on socket closure.</p>
 */
@Service
public class RealtimePublisher {

    private final SimpMessagingTemplate messagingTemplate;
    private final ConversationParticipantRepository participantRepository;

    public RealtimePublisher(SimpMessagingTemplate messagingTemplate,
                             ConversationParticipantRepository participantRepository) {
        this.messagingTemplate = messagingTemplate;
        this.participantRepository = participantRepository;
    }

    public void publishMessage(MessageResponse message) {
        RealtimeEvent event = RealtimeEvent.message(message);

        for (String username : participantUsernames(message.conversationId())) {
            messagingTemplate.convertAndSendToUser(username, "/queue/messages", event);
        }
    }

    public void publishTyping(TypingEvent typing) {
        RealtimeEvent event = RealtimeEvent.typing(typing);

        for (String username : participantUsernames(typing.conversationId())) {
            messagingTemplate.convertAndSendToUser(username, "/queue/typing", event);
        }
    }

    public void publishReceipt(ReceiptEvent receipt) {
        RealtimeEvent event = RealtimeEvent.receipt(receipt);

        for (String username : participantUsernames(receipt.conversationId())) {
            messagingTemplate.convertAndSendToUser(username, "/queue/receipts", event);
        }
    }

    public void publishGroupEvent(GroupEventPayload group, List<String> usernames) {
        RealtimeEvent event = RealtimeEvent.group(group);

        for (String username : usernames) {
            messagingTemplate.convertAndSendToUser(username, "/queue/group", event);
        }
    }

    public void publishPresence(PresenceEvent presence) {
        messagingTemplate.convertAndSend(RealtimeDestinations.presence(presence.userId()),
                RealtimeEvent.presence(presence));
    }

    public void sendPresenceStatus(String username, PresenceEvent presence) {
        messagingTemplate.convertAndSendToUser(username, "/queue/presence",
                RealtimeEvent.presence(presence));
    }

    public void sendError(String username, String code, String message) {
        messagingTemplate.convertAndSendToUser(username, "/queue/errors",
                RealtimeEvent.error(new RealtimeError(code, message)));
    }

    /** Publishes only after the surrounding transaction commits, never mid-write. */
    public void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    private List<String> participantUsernames(UUID conversationId) {
        return participantRepository.findUsernamesByConversationId(conversationId);
    }
}
