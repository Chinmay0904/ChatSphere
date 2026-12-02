package com.chatsphere.realtime.dto;

/** Delivered to /user/queue/errors when a STOMP frame is rejected after connection. */
public record RealtimeError(
        String code,
        String message
) {
}
