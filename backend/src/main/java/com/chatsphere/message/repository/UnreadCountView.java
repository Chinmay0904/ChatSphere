package com.chatsphere.message.repository;

import java.util.UUID;

/** Native projection row: unread messages per conversation for one participant. */
public interface UnreadCountView {

    UUID getConversationId();

    long getUnreadCount();
}
