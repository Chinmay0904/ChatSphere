package com.chatsphere.conversation.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

public record AddMembersRequest(
        @NotEmpty(message = "Select at least one member.")
        List<@NotNull UUID> userIds
) {
}
