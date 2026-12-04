package com.chatsphere.reaction.reaction;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.chatsphere.common.ApiPaths;
import com.chatsphere.conversation.service.ConversationService;
import com.chatsphere.message.service.MessageService;
import com.chatsphere.reaction.dto.ReactionResponse;
import com.chatsphere.reaction.entity.Reaction;
import com.chatsphere.reaction.repository.ReactionRepository;

@RestController
@RequestMapping(ApiPaths.REACTIONS)
public class ReactionController {

    private final ReactionRepository reactionRepository;
    private final MessageService messageService;
    private final ConversationService conversationService;

    public ReactionController(ReactionRepository reactionRepository, MessageService messageService,
                              ConversationService conversationService) {
        this.reactionRepository = reactionRepository;
        this.messageService = messageService;
        this.conversationService = conversationService;
    }

    @PostMapping
    public ResponseEntity<ReactionResponse> addReaction(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser,
        @RequestBody ReactionRequest request
    ) {
        // Verify user can access the message
        if (!messageService.userHasAccessToMessage(currentUser.id(), request.messageId())) {
            return ResponseEntity.status(403).build();
        }

        // Check for duplicate reaction
        var existingReaction = reactionRepository.findByUserIdAndMessageIdAndEmoji(
                currentUser.id(), request.messageId(), request.emoji());
        if (existingReaction.isPresent()) {
            return ResponseEntity.status(409).body(ReactionResponse.from(existingReaction.get()));
        }

        Reaction reaction = new Reaction();
        reaction.setMessage(messageService.getReferenceById(request.messageId()));
        reaction.setUserId(currentUser.id());
        reaction.setEmoji(request.emoji());

        Reaction saved = reactionRepository.save(reaction);
        return ResponseEntity.ok(ReactionResponse.from(saved));
    }

    @PatchMapping("/{reactionId}")
    public ResponseEntity<Void> removeReaction(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser,
        @PathVariable UUID reactionId
    ) {
        Reaction reaction = reactionRepository.findById(reactionId)
            .orElseThrow(() -> new IllegalArgumentException("Reaction not found"));

        // Only the user who added the reaction can remove it
        if (!reaction.getUserId().equals(currentUser.id())) {
            return ResponseEntity.status(403).build();
        }

        reactionRepository.delete(reaction);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/remove/{messageId}")
    public ResponseEntity<Void> removeReactionByMessage(
            @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser,
            @PathVariable UUID messageId,
            @RequestBody ReactionRemoveRequest request) {
        Reaction reaction = reactionRepository.findByUserIdAndMessageIdAndEmoji(
                currentUser.id(), messageId, request.emoji()).orElseThrow(() ->
                new IllegalArgumentException("Reaction not found"));
        reactionRepository.delete(reaction);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/conversation/{conversationId}")
    public ResponseEntity<List<ReactionResponse>> getReactionsForConversation(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser,
        @PathVariable UUID conversationId
    ) {
        conversationService.requireParticipant(conversationId, currentUser.id());
        return ResponseEntity.ok(reactionRepository.findByConversationId(conversationId).stream()
            .map(ReactionResponse::from)
            .toList());
    }

    @GetMapping("/message/{messageId}")
    public ResponseEntity<List<ReactionResponse>> getReactionsForMessage(
        @PathVariable UUID messageId
    ) {
        List<Reaction> reactions = reactionRepository.findByMessageId(messageId);
        return ResponseEntity.ok(reactions.stream()
            .map(ReactionResponse::from)
            .toList());
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<ReactionResponse>> getReactionsByUser(
        @PathVariable UUID userId
    ) {
        List<Reaction> reactions = reactionRepository.findByUserId(userId);
        return ResponseEntity.ok(reactions.stream()
            .map(ReactionResponse::from)
            .toList());
    }

    public record ReactionRequest(UUID messageId, String emoji) {}
    public record ReactionRemoveRequest(String emoji) {}
}