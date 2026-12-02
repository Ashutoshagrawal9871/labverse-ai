package com.labverse.api.research;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class CollaborationDtos {
    private CollaborationDtos() {
    }

    public record InviteRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotNull ProjectRole role) {
    }

    public record RoleRequest(@NotNull ProjectRole role) {
    }

    public record Member(
            UUID userId,
            String email,
            String displayName,
            ProjectRole role,
            Instant joinedAt) {
    }

    public record Invitation(
            UUID id,
            UUID projectId,
            String projectTitle,
            String inviteeEmail,
            String inviterName,
            ProjectRole role,
            CollaborationInvitation.Status status,
            Instant createdAt) {
    }

    public record CommentRequest(@NotBlank @Size(max = 4000) String body) {
    }

    public record Comment(
            UUID id,
            UUID projectId,
            UUID authorId,
            String authorName,
            String body,
            Instant createdAt,
            Instant updatedAt) {
    }
}
