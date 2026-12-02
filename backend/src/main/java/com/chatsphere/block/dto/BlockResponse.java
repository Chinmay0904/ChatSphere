package com.chatsphere.block.dto;

import java.time.Instant;
import java.util.UUID;

import com.chatsphere.block.entity.Block;

public record BlockResponse(
    UUID id,
    UUID blockerId,
    UUID blockedUserId,
    Instant createdAt
) {
    public static BlockResponse from(Block b) {
        return new BlockResponse(
            b.getId(),
            b.getBlocker().getId(),
            b.getBlockedUser().getId(),
            b.getCreatedAt()
        );
    }
}