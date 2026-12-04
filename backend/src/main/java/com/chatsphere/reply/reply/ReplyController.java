package com.chatsphere.reply.reply;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.chatsphere.common.ApiPaths;
import com.chatsphere.conversation.service.ConversationService;
import com.chatsphere.message.service.MessageService;
import com.chatsphere.reply.dto.ReplyRequest;
import com.chatsphere.reply.dto.ReplyResponse;
import com.chatsphere.reply.entity.ReplyReference;
import com.chatsphere.reply.repository.ReplyReferenceRepository;

@RestController
@RequestMapping(ApiPaths.REPLIES)
public class ReplyController {

    private final ReplyReferenceRepository replyRepository;
    private final MessageService messageService;
    private final ConversationService conversationService;

    public ReplyController(ReplyReferenceRepository replyRepository, MessageService messageService,
                           ConversationService conversationService) {
        this.replyRepository = replyRepository;
        this.messageService = messageService;
        this.conversationService = conversationService;
    }

    @PostMapping
    public ResponseEntity<ReplyResponse> createReply(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser,
        @RequestBody ReplyRequest request
    ) {
        // Verify user can access the original message
        if (!messageService.userHasAccessToMessage(currentUser.id(), request.originalMessageId())) {
            return ResponseEntity.status(403).build();
        }

        // Also verify user can access the conversation of the message being replied to
        if (!messageService.userHasAccessToMessage(currentUser.id(), request.messageId())) {
            return ResponseEntity.status(403).build();
        }

        // Check for duplicate reply reference
        if (replyRepository.findByMessageIdAndOriginalMessageId(
                request.messageId(), request.originalMessageId()).isPresent()) {
            // Reply already exists for this message pair
            var existing = replyRepository.findByMessageIdAndOriginalMessageId(
                request.messageId(), request.originalMessageId()).get();
            return ResponseEntity.ok(ReplyResponse.from(existing));
        }

        ReplyReference reply = new ReplyReference();
        reply.setMessage(getMessageById(request.messageId()));
        reply.setOriginalMessage(getMessageById(request.originalMessageId()));

        // Create quoted preview (first 500 chars of original message content)
        String originalContent = messageService.getMessageContent(request.originalMessageId());
        if (originalContent != null && originalContent.length() > 500) {
            reply.setQuotedPreview(originalContent.substring(0, 500));
        } else {
            reply.setQuotedPreview(originalContent != null ? originalContent : "");
        }

        ReplyReference saved = replyRepository.save(reply);
        return ResponseEntity.ok(ReplyResponse.from(saved));
    }

    @GetMapping("/conversation/{conversationId}")
    public ResponseEntity<List<ReplyResponse>> getRepliesForConversation(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser,
        @PathVariable UUID conversationId
    ) {
        conversationService.requireParticipant(conversationId, currentUser.id());
        return ResponseEntity.ok(replyRepository.findByConversationId(conversationId).stream()
            .map(ReplyResponse::from)
            .toList());
    }

    @GetMapping("/message/{messageId}")
    public ResponseEntity<List<ReplyResponse>> getRepliesForMessage(
        @PathVariable UUID messageId
    ) {
        List<ReplyReference> replies = replyRepository.findByMessageId(messageId);
        return ResponseEntity.ok(replies.stream()
            .map(ReplyResponse::from)
            .toList());
    }

    @GetMapping("/original/{originalMessageId}")
    public ResponseEntity<List<ReplyResponse>> getRepliesToMessage(
        @PathVariable UUID originalMessageId
    ) {
        List<ReplyReference> replies = replyRepository.findByOriginalMessageId(originalMessageId);
        return ResponseEntity.ok(replies.stream()
            .map(ReplyResponse::from)
            .toList());
    }

    private com.chatsphere.message.entity.Message getMessageById(UUID id) {
        return messageService.getMessageById(id).orElseThrow(() -> new IllegalArgumentException("Message not found"));
    }

    public record ReplyRequest(UUID messageId, UUID originalMessageId, String content) {}
}