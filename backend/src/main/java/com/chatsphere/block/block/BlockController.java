package com.chatsphere.block.block;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.chatsphere.block.dto.BlockRequest;
import com.chatsphere.block.dto.BlockResponse;
import com.chatsphere.block.entity.Block;
import com.chatsphere.block.repository.BlockRepository;
import com.chatsphere.user.entity.User;
import com.chatsphere.user.repository.UserRepository;

@RestController
@RequestMapping({"/api/v1/blocks", "/api/blocks"})
public class BlockController {

    private final BlockRepository blockRepository;
    private final UserRepository userRepository;

    public BlockController(BlockRepository blockRepository, UserRepository userRepository) {
        this.blockRepository = blockRepository;
        this.userRepository = userRepository;
    }

    @PostMapping
    public ResponseEntity<BlockResponse> blockUser(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser,
        @RequestBody BlockRequest request
    ) {
        // Cannot block yourself
        if (request.blockedUserId().equals(currentUser.id())) {
            return ResponseEntity.badRequest().build();
        }

        // Check if already blocked
        if (blockRepository.existsByBlockerIdAndBlockedUserId(currentUser.id(), request.blockedUserId())) {
            return ResponseEntity.status(409).build();
        }

        User blocker = userRepository.getReferenceById(currentUser.id());
        User blockedUser = userRepository.getReferenceById(request.blockedUserId());

        Block block = new Block();
        block.setBlocker(blocker);
        block.setBlockedUser(blockedUser);

        Block saved = blockRepository.save(block);
        return ResponseEntity.ok(BlockResponse.from(saved));
    }

    @DeleteMapping("/{blockedUserId}")
    public ResponseEntity<Void> unblockUser(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser,
        @PathVariable UUID blockedUserId
    ) {
        Block block = blockRepository.findByBlockerIdAndBlockedUserId(currentUser.id(), blockedUserId)
            .orElseThrow(() -> new IllegalArgumentException("Block not found"));

        // Only the blocker can remove the block
        if (!block.getBlocker().getId().equals(currentUser.id())) {
            return ResponseEntity.status(403).build();
        }

        blockRepository.delete(block);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/blocked")
    public ResponseEntity<List<UUID>> getBlockedUsers(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser
    ) {
        List<UUID> blockedUserIds = blockRepository.findBlockedUserIds(currentUser.id());
        return ResponseEntity.ok(blockedUserIds);
    }

    @GetMapping("/is-blocked/{userId}")
    public ResponseEntity<Boolean> isBlocked(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser,
        @PathVariable UUID userId
    ) {
        boolean blocked = blockRepository.existsByBlockerIdAndBlockedUserId(currentUser.id(), userId);
        return ResponseEntity.ok(blocked);
    }
}