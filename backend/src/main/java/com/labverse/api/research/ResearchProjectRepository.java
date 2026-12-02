package com.labverse.api.research;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResearchProjectRepository extends JpaRepository<ResearchProject, UUID> {
    List<ResearchProject> findAllByOwnerIdOrderByUpdatedAtDesc(UUID ownerId);

    Optional<ResearchProject> findByIdAndOwnerId(UUID id, UUID ownerId);

    List<ResearchProject> findAllByIdInOrderByUpdatedAtDesc(List<UUID> ids);
}
