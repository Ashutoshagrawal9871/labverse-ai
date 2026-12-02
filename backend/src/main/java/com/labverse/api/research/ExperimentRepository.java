package com.labverse.api.research;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExperimentRepository extends JpaRepository<Experiment, UUID> {
    List<Experiment> findAllByProjectIdOrderByUpdatedAtDesc(UUID projectId);

    List<Experiment> findTop11ByProjectIdOrderByUpdatedAtDesc(UUID projectId);

    Optional<Experiment> findByIdAndProjectId(UUID id, UUID projectId);
}
