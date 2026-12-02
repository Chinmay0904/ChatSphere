package com.chatsphere.realtime;

import com.chatsphere.auth.AuthUserDetails;
import com.chatsphere.conversation.service.ConversationService;
import com.chatsphere.exception.ApiException;
import com.chatsphere.message.dto.MessageResponse;
import com.chatsphere.message.dto.SendMessageRequest;
import com.chatsphere.message.service.MessageService;
import com.chatsphere.realtime.dto.PresenceEvent;
import com.chatsphere.realtime.dto.PresenceStatusRequest;
import com.chatsphere.realtime.dto.ReceiptEvent;
import com.chatsphere.realtime.dto.ReceiptRequest;
import com.chatsphere.realtime.dto.SendChatMessageRequest;
import com.chatsphere.realtime.dto.TypingRequest;
import com.chatsphere.realtime.presence.PresenceService;
import com.chatsphere.realtime.receipt.ReceiptService;
import com.chatsphere.realtime.typing.TypingService;
import jakarta.validation.Valid;
import java.security.Principal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;

/**
 * WebSocket entry points. The HTTP session principal is the only source of identity; payloads
 * never carry a sender id. Membership is checked before any write or fan-out.
 */
@Controller
public class ChatRealtimeController {

    private static final Logger log = LoggerFactory.getLogger(ChatRealtimeController.class);

    private final MessageService messageService;
    private final ConversationService conversationService;
    private final ReceiptService receiptService;
    private final TypingService typingService;
    private final PresenceService presenceService;
    private final RealtimePublisher publisher;

    public ChatRealtimeController(MessageService messageService,
                                  ConversationService conversationService,
                                  ReceiptService receiptService,
                                  TypingService typingService,
                                  PresenceService presenceService,
                                  RealtimePublisher publisher) {
        this.messageService = messageService;
        this.conversationService = conversationService;
        this.receiptService = receiptService;
        this.typingService = typingService;
        this.presenceService = presenceService;
        this.publisher = publisher;
    }

    @MessageMapping("/chat.send")
    public void send(@Valid @Payload SendChatMessageRequest request, Principal principal) {
        AuthUserDetails user = user(principal);
        MessageResponse message = messageService.send(request.conversationId(), user.id(),
                new SendMessageRequest(request.clientMessageId(), request.type(), request.content()));

        // Broadcast only after the transaction committed and the row is durable.
        publisher.publishMessage(message);
    }

    @MessageMapping("/chat.typing")
    public void typing(@Valid @Payload TypingRequest request, Principal principal) {
        AuthUserDetails user = user(principal);
        conversationService.requireParticipant(request.conversationId(), user.id());

        typingService.typing(request.conversationId(), user.id(), user.getUsername(),
                user.displayName(), request.typing());
    }

    @MessageMapping("/chat.delivered")
    public void delivered(@Valid @Payload ReceiptRequest request, Principal principal) {
        ReceiptEvent event = receiptService.markDelivered(request.conversationId(),
                user(principal).id(), request.upToSequence());
        if (event != null) {
            publisher.publishReceipt(event);
        }
    }

    @MessageMapping("/chat.read")
    public void read(@Valid @Payload ReceiptRequest request, Principal principal) {
        ReceiptEvent event = receiptService.markRead(request.conversationId(),
                user(principal).id(), request.upToSequence());
        if (event != null) {
            publisher.publishReceipt(event);
        }
    }

    @MessageMapping("/presence.heartbeat")
    public void heartbeat(Principal principal,
                          @Header(name = "simpSessionId", required = false) String sessionId) {
        if (sessionId != null) {
            presenceService.heartbeat(user(principal).id(), sessionId);
        }
    }

    /** Lets a newly subscribed client learn the current state before the next transition. */
    @MessageMapping("/presence.status")
    public void presenceStatus(@Valid @Payload PresenceStatusRequest request, Principal principal) {
        PresenceEvent event = new PresenceEvent(request.userId(),
                presenceService.status(request.userId()),
                presenceService.lastSeenAt(request.userId()),
                presenceService.sessionCount(request.userId()));

        publisher.sendPresenceStatus(user(principal).getUsername(), event);
    }

    @MessageExceptionHandler
    public void handleException(Exception ex, Principal principal) {
        String code = "realtime-error";
        String message = "The realtime request was rejected.";

        if (ex instanceof ApiException apiException) {
            code = apiException.problemType();
            message = apiException.getMessage();
        } else if (ex instanceof IllegalArgumentException) {
            code = "validation-failed";
            message = ex.getMessage();
        } else {
            log.warn("Realtime request failed", ex);
        }

        if (principal != null) {
            publisher.sendError(principal.getName(), code, message);
        }
    }

    private AuthUserDetails user(Principal principal) {
        if (principal instanceof Authentication authentication
                && authentication.getPrincipal() instanceof AuthUserDetails details) {
            return details;
        }
        throw new IllegalStateException("Authenticated realtime principal is required.");
    }
}
