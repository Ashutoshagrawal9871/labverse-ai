package com.labverse.api.research;

import java.time.Instant;
import java.util.UUID;

public final class PopulationGrowthDtos {
    private PopulationGrowthDtos() {
    }

    public record RunRequest(LogisticPopulationGrowthModel.Parameters parameters) {
    }

    public record Summary(
            UUID id,
            int experimentRevision,
            String modelKey,
            String modelVersion,
            double durationDays,
            double initialPopulation,
            double finalPopulation,
            double percentChange,
            Instant createdAt) {
        static Summary from(PopulationGrowthRun run) {
            LogisticPopulationGrowthModel.Output output = run.getResults();
            return new Summary(
                    run.getId(),
                    run.getExperimentRevision(),
                    run.getModelKey(),
                    run.getModelVersion(),
                    output.durationDays(),
                    output.initialPopulation(),
                    output.finalPopulation(),
                    output.percentChange(),
                    run.getCreatedAt());
        }
    }

    public record Response(
            UUID id,
            UUID experimentId,
            int experimentRevision,
            String modelKey,
            String modelVersion,
            LogisticPopulationGrowthModel.Parameters parameters,
            LogisticPopulationGrowthModel.Output results,
            Instant createdAt) {
        static Response from(PopulationGrowthRun run) {
            return new Response(
                    run.getId(),
                    run.getExperimentId(),
                    run.getExperimentRevision(),
                    run.getModelKey(),
                    run.getModelVersion(),
                    run.getParameters(),
                    run.getResults(),
                    run.getCreatedAt());
        }
    }
}
