package com.labverse.api.research;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CollaborationInvitationRepository extends JpaRepository<CollaborationInvitation, UUID> {
    List<CollaborationInvitation> findAllByInviteeIdAndStatusOrderByCreatedAtDesc(
            UUID inviteeId, CollaborationInvitation.Status status);

    List<CollaborationInvitation> findAllByProjectIdAndStatusOrderByCreatedAtDesc(
            UUID projectId, CollaborationInvitation.Status status);

    Optional<CollaborationInvitation> findByIdAndProjectId(UUID id, UUID projectId);

    boolean existsByProjectIdAndInviteeIdAndStatus(
            UUID projectId, UUID inviteeId, CollaborationInvitation.Status status);
}
