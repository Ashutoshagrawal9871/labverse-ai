package com.labverse.api.research;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExperimentEvolutionRecommendationRepository
        extends JpaRepository<ExperimentEvolutionRecommendation, UUID> {
    List<ExperimentEvolutionRecommendation> findTop30ByProjectIdOrderByCreatedAtDesc(UUID projectId);

    Optional<ExperimentEvolutionRecommendation> findByIdAndProjectId(UUID id, UUID projectId);
}
