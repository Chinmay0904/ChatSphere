package com.chatsphere.common.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class PageResponseTest {

    @Test
    void emptyPageHasNoCursorAndNoMoreItems() {
        PageResponse<String> page = PageResponse.empty();

        assertThat(page.items()).isEmpty();
        assertThat(page.nextCursor()).isNull();
        assertThat(page.hasMore()).isFalse();
    }

    @Test
    void pageKeepsItemsAndCursor() {
        PageResponse<String> page = new PageResponse<>(
                List.of("a", "b"), "2026-12-01T10:20:03Z|9b2a", true);

        assertThat(page.items()).containsExactly("a", "b");
        assertThat(page.nextCursor()).isEqualTo("2026-12-01T10:20:03Z|9b2a");
        assertThat(page.hasMore()).isTrue();
    }
}
