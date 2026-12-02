package com.chatsphere.conversation;

import com.chatsphere.auth.AuthUserDetails;
import com.chatsphere.common.ApiPaths;
import com.chatsphere.common.dto.PageResponse;
import com.chatsphere.conversation.dto.ConversationResponse;
import com.chatsphere.conversation.dto.DirectConversationRequest;
import com.chatsphere.conversation.service.ConversationService;
import com.chatsphere.message.dto.MessageResponse;
import com.chatsphere.message.dto.SendMessageRequest;
import com.chatsphere.message.dto.EditMessageRequest;
import com.chatsphere.message.service.MessageService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Conversations and messages. The caller id always comes from the session principal; path ids
 * are never trusted for authorization.
 */
@RestController
@RequestMapping({ApiPaths.CONVERSATIONS, ApiPaths.CONVERSATIONS_ALIAS})
@Validated
public class ConversationController {

    private final ConversationService conversationService;
    private final MessageService messageService;

    public ConversationController(ConversationService conversationService,
                                  MessageService messageService) {
        this.conversationService = conversationService;
        this.messageService = messageService;
    }

    @PostMapping("/direct")
    public ConversationResponse createDirect(
            @AuthenticationPrincipal AuthUserDetails principal,
            @Valid @RequestBody DirectConversationRequest request) {
        return conversationService.createDirect(principal.id(), request.userId());
    }

    @GetMapping
    public List<ConversationResponse> list(
            @AuthenticationPrincipal AuthUserDetails principal,
            @RequestParam(name = "limit", required = false) @Min(1) @Max(100) Integer limit) {
        return conversationService.list(principal.id(), limit);
    }

    @GetMapping("/{id}")
    public ConversationResponse get(@AuthenticationPrincipal AuthUserDetails principal,
                                    @PathVariable UUID id) {
        return conversationService.get(id, principal.id());
    }

    @GetMapping("/{id}/messages")
    public PageResponse<MessageResponse> messages(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable UUID id,
            @RequestParam(name = "beforeSeq", required = false) @Positive Long beforeSeq,
            @RequestParam(name = "limit", required = false) @Min(1) @Max(100) Integer limit) {
        return messageService.history(id, principal.id(), beforeSeq, limit);
    }

    @PostMapping("/{id}/messages")
    public ResponseEntity<MessageResponse> send(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable UUID id,
            @Valid @RequestBody SendMessageRequest request) {
        MessageResponse message = messageService.send(id, principal.id(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(message);
    }

    @PatchMapping("/{id}/messages")
    public ResponseEntity<MessageResponse> edit(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable UUID id,
            @Valid @RequestBody EditMessageRequest request,
            @RequestParam UUID messageId) {
        MessageResponse message = messageService.edit(id, principal.id(), messageId, request);
        return ResponseEntity.ok(message);
    }

    @DeleteMapping("/{id}/messages")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable UUID id,
            @RequestParam UUID messageId) {
        messageService.delete(id, principal.id(), messageId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/messages/search")
    public PageResponse<MessageResponse> search(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable UUID id,
            @RequestParam String query,
            @RequestParam(name = "beforeSeq", required = false) @Positive Long beforeSeq,
            @RequestParam(name = "limit", required = false) @Min(1) @Max(100) Integer limit) {
        return messageService.search(id, principal.id(), query, beforeSeq, limit);
    }

    @PostMapping("/{id}/read")
    public ResponseEntity<Void> markRead(@AuthenticationPrincipal AuthUserDetails principal,
                                         @PathVariable UUID id) {
        conversationService.markRead(id, principal.id());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/pin")
    public ResponseEntity<Void> pin(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable UUID id,
            @RequestParam boolean pinned) {
        conversationService.pin(id, principal.id(), pinned);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/archive")
    public ResponseEntity<Void> archive(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable UUID id,
            @RequestParam boolean archived) {
        conversationService.archive(id, principal.id(), archived);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/mute")
    public ResponseEntity<Void> mute(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable UUID id,
            @RequestParam boolean muted) {
        conversationService.mute(id, principal.id(), muted);
        return ResponseEntity.noContent().build();
    }
}
