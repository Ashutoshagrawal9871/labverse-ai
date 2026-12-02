package com.labverse.api.research;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectCollaboratorRepository extends JpaRepository<ProjectCollaborator, UUID> {
    Optional<ProjectCollaborator> findByProjectIdAndUserId(UUID projectId, UUID userId);

    List<ProjectCollaborator> findAllByProjectIdOrderByCreatedAtAsc(UUID projectId);

    List<ProjectCollaborator> findAllByUserId(UUID userId);

    boolean existsByProjectIdAndUserId(UUID projectId, UUID userId);

    void deleteByProjectIdAndUserId(UUID projectId, UUID userId);
}
