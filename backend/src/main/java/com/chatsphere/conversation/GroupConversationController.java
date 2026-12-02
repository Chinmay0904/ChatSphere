package com.chatsphere.conversation;

import com.chatsphere.auth.AuthUserDetails;
import com.chatsphere.common.ApiPaths;
import com.chatsphere.conversation.dto.AddMembersRequest;
import com.chatsphere.conversation.dto.ConversationMember;
import com.chatsphere.conversation.dto.ConversationResponse;
import com.chatsphere.conversation.dto.CreateGroupRequest;
import com.chatsphere.conversation.dto.UpdateGroupRequest;
import com.chatsphere.conversation.dto.UpdateMemberRoleRequest;
import com.chatsphere.conversation.service.GroupService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Group-only operations. The caller is always the session principal, never a payload field. */
@RestController
@RequestMapping({ApiPaths.CONVERSATIONS, ApiPaths.CONVERSATIONS_ALIAS})
public class GroupConversationController {

    private final GroupService groupService;

    public GroupConversationController(GroupService groupService) {
        this.groupService = groupService;
    }

    @PostMapping("/groups")
    public ResponseEntity<ConversationResponse> create(
            @AuthenticationPrincipal AuthUserDetails principal,
            @Valid @RequestBody CreateGroupRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(groupService.create(principal.id(), request));
    }

    @PutMapping("/{id}")
    public ConversationResponse update(@AuthenticationPrincipal AuthUserDetails principal,
                                       @PathVariable UUID id,
                                       @Valid @RequestBody UpdateGroupRequest request) {
        return groupService.update(id, principal.id(), request);
    }

    @PostMapping("/{id}/members")
    public ConversationResponse addMembers(@AuthenticationPrincipal AuthUserDetails principal,
                                           @PathVariable UUID id,
                                           @Valid @RequestBody AddMembersRequest request) {
        return groupService.addMembers(id, principal.id(), request);
    }

    @DeleteMapping("/{id}/members/{userId}")
    public ResponseEntity<Void> removeMember(@AuthenticationPrincipal AuthUserDetails principal,
                                             @PathVariable UUID id,
                                             @PathVariable UUID userId) {
        groupService.removeMember(id, principal.id(), userId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/members/{userId}/role")
    public ResponseEntity<Void> changeRole(@AuthenticationPrincipal AuthUserDetails principal,
                                           @PathVariable UUID id,
                                           @PathVariable UUID userId,
                                           @Valid @RequestBody UpdateMemberRoleRequest request) {
        groupService.changeRole(id, principal.id(), userId, request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/leave")
    public ResponseEntity<Void> leave(@AuthenticationPrincipal AuthUserDetails principal,
                                      @PathVariable UUID id) {
        groupService.leave(id, principal.id());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/members")
    public List<ConversationMember> members(@AuthenticationPrincipal AuthUserDetails principal,
                                            @PathVariable UUID id) {
        return groupService.members(id, principal.id());
    }
}
