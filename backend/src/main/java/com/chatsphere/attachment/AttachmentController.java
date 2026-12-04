package com.chatsphere.attachment;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.chatsphere.common.ApiPaths;
import com.chatsphere.message.service.MessageService;
import com.chatsphere.attachment.dto.AttachmentResponse;
import com.chatsphere.attachment.entity.Attachment;

@RestController
@RequestMapping(ApiPaths.ATTACHMENT)
public class AttachmentController {

    private final AttachmentService attachmentService;
    private final MessageService messageService;

    public AttachmentController(AttachmentService attachmentService, MessageService messageService) {
        this.attachmentService = attachmentService;
        this.messageService = messageService;
    }

    @PostMapping("/upload")
    public ResponseEntity<AttachmentResponse> upload(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser,
        @RequestParam("file") MultipartFile file,
        @RequestParam UUID messageId,
        @RequestParam(value = "durationMs", required = false) Long durationMs
    ) {
        var attachment = attachmentService.store(
            currentUser.id(), file, messageId, durationMs
        );
        return ResponseEntity.ok(attachment);
    }

    @GetMapping("/conversation/{conversationId}")
    public ResponseEntity<java.util.List<AttachmentResponse>> listForConversation(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser,
        @PathVariable UUID conversationId
    ) {
        return ResponseEntity.ok(attachmentService.listForConversation(currentUser.id(), conversationId));
    }

    @GetMapping("/message/{messageId}")
    public ResponseEntity<java.util.List<AttachmentResponse>> listForMessage(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser,
        @PathVariable UUID messageId
    ) {
        return ResponseEntity.ok(attachmentService.listForMessage(currentUser.id(), messageId));
    }

    @GetMapping("/download/{storageKey}")
    public ResponseEntity<byte[]> download(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser,
        @PathVariable String storageKey
    ) {
        byte[] content = attachmentService.retrieve(currentUser.id(), storageKey);
        Attachment attachment = attachmentService.findAttachment(storageKey)
            .orElseThrow(() -> new RuntimeException("Attachment not found"));

        String mimeType = attachment.getMimeType();
        return ResponseEntity.ok()
            .header("Content-Type", mimeType)
            .header("Content-Disposition",
                "inline; filename=\"" + attachment.getOriginalFilename() + "\"")
            .body(content);
    }

    @PatchMapping("/delete/{attachmentId}")
    public ResponseEntity<Void> delete(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser,
        @PathVariable UUID attachmentId
    ) {
        attachmentService.delete(currentUser.id(), attachmentId);
        return ResponseEntity.noContent().build();
    }
}