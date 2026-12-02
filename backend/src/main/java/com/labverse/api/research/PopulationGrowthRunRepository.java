package com.labverse.api.research;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PopulationGrowthRunRepository extends JpaRepository<PopulationGrowthRun, UUID> {
    List<PopulationGrowthRun> findAllByExperimentIdOrderByCreatedAtDesc(UUID experimentId);

    List<PopulationGrowthRun> findTop10ByExperimentIdOrderByCreatedAtDesc(UUID experimentId);

    Optional<PopulationGrowthRun> findByIdAndExperimentId(UUID id, UUID experimentId);
}
