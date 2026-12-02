package com.chatsphere.realtime;

import com.chatsphere.auth.AuthUserDetails;
import com.chatsphere.conversation.service.ConversationService;
import java.security.Principal;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Component;

/**
 * Rejects unauthenticated CONNECT frames, unapproved destinations, and subscriptions to
 * conversations the user does not belong to. Thread safety comes from the interceptor being
 * stateless; the conversation check hits the same participant table as the REST API.
 */
@Component
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private static final Logger log = LoggerFactory.getLogger(StompAuthChannelInterceptor.class);

    private static final Pattern CONVERSATION_TOPIC = Pattern.compile(
            "^/topic/conversations/([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}"
                    + "-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})(?:/(?:typing|receipts))?$");
    private static final Pattern PRESENCE_TOPIC = Pattern.compile(
            "^/topic/presence/([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}"
                    + "-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})$");

    private static final Set<String> ALLOWED_USER_QUEUES = Set.of(
            RealtimeDestinations.USER_MESSAGES,
            RealtimeDestinations.USER_RECEIPTS,
            RealtimeDestinations.USER_TYPING,
            RealtimeDestinations.USER_GROUP,
            RealtimeDestinations.USER_PRESENCE,
            RealtimeDestinations.USER_ERRORS);

    private static final Set<String> ALLOWED_SEND_DESTINATIONS = Set.of(
            RealtimeDestinations.SEND,
            RealtimeDestinations.TYPING,
            RealtimeDestinations.READ,
            RealtimeDestinations.DELIVERED,
            RealtimeDestinations.HEARTBEAT,
            RealtimeDestinations.PRESENCE_STATUS);

    private final ConversationService conversationService;

    public StompAuthChannelInterceptor(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(
                message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        StompCommand command = accessor.getCommand();

        if (StompCommand.CONNECT.equals(command)) {
            authenticate(accessor);
            return message;
        }

        if (StompCommand.SEND.equals(command)) {
            requireUser(accessor);
            if (!ALLOWED_SEND_DESTINATIONS.contains(accessor.getDestination())) {
                throw new MessagingException("Destination is not allowed.");
            }
            return message;
        }

        if (StompCommand.SUBSCRIBE.equals(command)) {
            AuthUserDetails user = requireUser(accessor);
            authorizeSubscription(accessor.getDestination(), user);
        }

        return message;
    }

    private void authenticate(StompHeaderAccessor accessor) {
        if (accessor.getUser() != null) {
            return;
        }

        Map<String, Object> attributes = accessor.getSessionAttributes();
        Object value = attributes == null
                ? null
                : attributes.get(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);

        if (value instanceof SecurityContext context) {
            Authentication authentication = context.getAuthentication();
            if (authentication != null && authentication.isAuthenticated()) {
                accessor.setUser(authentication);
                return;
            }
        }

        log.debug("Rejected unauthenticated STOMP CONNECT");
        throw new MessagingException("Authentication required.");
    }

    private AuthUserDetails requireUser(StompHeaderAccessor accessor) {
        Principal principal = accessor.getUser();
        if (principal instanceof Authentication authentication
                && authentication.getPrincipal() instanceof AuthUserDetails details
                && authentication.isAuthenticated()) {
            return details;
        }
        throw new MessagingException("Authentication required.");
    }

    private void authorizeSubscription(String destination, AuthUserDetails user) {
        if (destination == null) {
            throw new MessagingException("Subscription destination is required.");
        }

        if (ALLOWED_USER_QUEUES.contains(destination)) {
            return;
        }

        Matcher conversation = CONVERSATION_TOPIC.matcher(destination);
        if (conversation.matches()) {
            UUID conversationId = UUID.fromString(conversation.group(1));
            try {
                conversationService.requireParticipant(conversationId, user.id());
            } catch (RuntimeException ex) {
                log.warn("Rejected subscription by {} to conversation {}", user.id(), conversationId);
                throw new MessagingException("Not authorized for this conversation.");
            }
            return;
        }

        if (PRESENCE_TOPIC.matcher(destination).matches()) {
            return;
        }

        log.warn("Rejected subscription by {} to {}", user.id(), destination);
        throw new MessagingException("Subscription destination is not allowed.");
    }
}
