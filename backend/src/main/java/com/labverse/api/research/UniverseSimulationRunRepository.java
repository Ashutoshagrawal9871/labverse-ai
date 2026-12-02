package com.labverse.api.research;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UniverseSimulationRunRepository extends JpaRepository<UniverseSimulationRun, UUID> {
    List<UniverseSimulationRun> findAllByExperimentIdOrderByCreatedAtDesc(UUID experimentId);

    List<UniverseSimulationRun> findTop10ByExperimentIdOrderByCreatedAtDesc(UUID experimentId);

    Optional<UniverseSimulationRun> findByIdAndExperimentId(UUID id, UUID experimentId);
}
