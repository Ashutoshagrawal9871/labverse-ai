package com.labverse.api.research;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExperimentRevisionRepository extends JpaRepository<ExperimentRevision, UUID> {
    List<ExperimentRevision> findAllByExperimentIdOrderByRevisionNumberDesc(UUID experimentId);

    Optional<ExperimentRevision> findByExperimentIdAndRevisionNumber(UUID experimentId, int revisionNumber);
}
