package com.labverse.api.research;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "collaboration_invitations")
public class CollaborationInvitation {
    @Id
    private UUID id;

    @Column(name = "project_id", nullable = false, updatable = false)
    private UUID projectId;

    @Column(name = "invitee_id", nullable = false, updatable = false)
    private UUID inviteeId;

    @Column(name = "invited_by", nullable = false, updatable = false)
    private UUID invitedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ProjectRole role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Status status = Status.PENDING;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "responded_at")
    private Instant respondedAt;

    protected CollaborationInvitation() {
    }

    public CollaborationInvitation(UUID projectId, UUID inviteeId, UUID invitedBy, ProjectRole role) {
        this.projectId = projectId;
        this.inviteeId = inviteeId;
        this.invitedBy = invitedBy;
        this.role = role;
    }

    @PrePersist
    void onCreate() {
        if (id == null) id = UUID.randomUUID();
        if (createdAt == null) createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getProjectId() {
        return projectId;
    }

    public UUID getInviteeId() {
        return inviteeId;
    }

    public UUID getInvitedBy() {
        return invitedBy;
    }

    public ProjectRole getRole() {
        return role;
    }

    public Status getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getRespondedAt() {
        return respondedAt;
    }

    public void accept() {
        respond(Status.ACCEPTED);
    }

    public void decline() {
        respond(Status.DECLINED);
    }

    public void revoke() {
        respond(Status.REVOKED);
    }

    private void respond(Status next) {
        if (status != Status.PENDING) {
            throw new IllegalStateException("Invitation is no longer pending.");
        }
        status = next;
        respondedAt = Instant.now();
    }

    public enum Status {
        PENDING,
        ACCEPTED,
        DECLINED,
        REVOKED
    }
}
