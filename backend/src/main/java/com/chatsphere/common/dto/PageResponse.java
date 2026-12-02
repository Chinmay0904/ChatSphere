package com.chatsphere.common.dto;

import java.util.List;

/**
 * Cursor-pagination envelope. {@code nextCursor} is {@code null} on the last page;
 * the cursor format is defined per endpoint (for messages: {@code createdAt|id}).
 */
public record PageResponse<T>(List<T> items, String nextCursor, boolean hasMore) {

    public PageResponse {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public static <T> PageResponse<T> empty() {
        return new PageResponse<>(List.of(), null, false);
    }
}
