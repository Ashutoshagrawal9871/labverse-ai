package com.labverse.api.research;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyntheticMeasurementRunRepository extends JpaRepository<SyntheticMeasurementRun, UUID> {
    List<SyntheticMeasurementRun> findAllByExperimentIdOrderByCreatedAtDesc(UUID experimentId);

    List<SyntheticMeasurementRun> findTop2ByExperimentIdOrderByCreatedAtDesc(UUID experimentId);

    List<SyntheticMeasurementRun> findTop10ByExperimentIdOrderByCreatedAtDesc(UUID experimentId);

    Optional<SyntheticMeasurementRun> findByIdAndExperimentId(UUID id, UUID experimentId);
}
