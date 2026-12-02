package com.chatsphere.realtime;

import java.util.UUID;

/** Every STOMP destination in one place so security rules and handlers cannot drift apart. */
public final class RealtimeDestinations {

    public static final String SEND = "/app/chat.send";
    public static final String TYPING = "/app/chat.typing";
    public static final String READ = "/app/chat.read";
    public static final String DELIVERED = "/app/chat.delivered";
    public static final String HEARTBEAT = "/app/presence.heartbeat";
    public static final String PRESENCE_STATUS = "/app/presence.status";

    public static final String USER_MESSAGES = "/user/queue/messages";
    public static final String USER_RECEIPTS = "/user/queue/receipts";
    public static final String USER_TYPING = "/user/queue/typing";
    public static final String USER_GROUP = "/user/queue/group";
    public static final String USER_PRESENCE = "/user/queue/presence";
    public static final String USER_ERRORS = "/user/queue/errors";

    public static String conversation(UUID conversationId) {
        return "/topic/conversations/" + conversationId;
    }

    public static String typing(UUID conversationId) {
        return "/topic/conversations/" + conversationId + "/typing";
    }

    public static String receipts(UUID conversationId) {
        return "/topic/conversations/" + conversationId + "/receipts";
    }

    public static String presence(UUID userId) {
        return "/topic/presence/" + userId;
    }

    private RealtimeDestinations() {
    }
}
