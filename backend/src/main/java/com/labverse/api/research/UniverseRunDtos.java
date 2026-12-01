package com.labverse.api.research;

import java.time.Instant;
import java.util.UUID;

public final class UniverseRunDtos {
    private UniverseRunDtos() {
    }

    public record RunRequest(UniverseNBodyModel.Parameters parameters) {
    }

    public record Summary(
            UUID id,
            int experimentRevision,
            String modelKey,
            String modelVersion,
            int objectCount,
            double durationYears,
            double initialTotalEnergy,
            double finalTotalEnergy,
            Instant createdAt) {
        static Summary from(UniverseSimulationRun run) {
            UniverseNBodyModel.Output output = run.getResults();
            UniverseNBodyModel.Sample initial = output.samples().get(0);
            UniverseNBodyModel.Sample last = output.samples().get(output.samples().size() - 1);
            return new Summary(
                    run.getId(),
                    run.getExperimentRevision(),
                    run.getModelKey(),
                    run.getModelVersion(),
                    run.getParameters().bodies().size(),
                    output.durationYears(),
                    initial.totalEnergy(),
                    last.totalEnergy(),
                    run.getCreatedAt());
        }
    }

    public record Response(
            UUID id,
            UUID experimentId,
            int experimentRevision,
            String modelKey,
            String modelVersion,
            UniverseNBodyModel.Parameters parameters,
            UniverseNBodyModel.Output results,
            Instant createdAt) {
        static Response from(UniverseSimulationRun run) {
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
