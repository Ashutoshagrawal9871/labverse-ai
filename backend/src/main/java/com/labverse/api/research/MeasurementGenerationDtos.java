package com.labverse.api.research;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

public final class MeasurementGenerationDtos {
    private MeasurementGenerationDtos() {
    }

    public static final String SYNTHETIC_DATA_WARNING =
            "AI-generated synthetic data only. These values are not real experimental observations.";

    public record RunRequest(
            @NotNull @Min(1) @Max(100) Integer observationCount,
            boolean confirmExternalProcessing) {
    }

    public record Availability(boolean available, boolean requiresExternalProcessingConsent, String message) {
    }

    public record Summary(
            UUID id,
            int experimentRevision,
            String providerKey,
            String modelKey,
            int observationCount,
            Instant createdAt) {
        static Summary from(SyntheticMeasurementRun run) {
            return new Summary(
                    run.getId(),
                    run.getExperimentRevision(),
                    run.getProviderKey(),
                    run.getModelKey(),
                    run.getResults().observations().size(),
                    run.getCreatedAt());
        }
    }

    public record Response(
            UUID id,
            UUID experimentId,
            int experimentRevision,
            String providerKey,
            String modelKey,
            String adapterVersion,
            RunRequest request,
            SyntheticMeasurementProvider.GeneratedDataset results,
            boolean synthetic,
            String warning,
            Instant createdAt) {
        static Response from(SyntheticMeasurementRun run) {
            return new Response(
                    run.getId(),
                    run.getExperimentId(),
                    run.getExperimentRevision(),
                    run.getProviderKey(),
                    run.getModelKey(),
                    run.getAdapterVersion(),
                    run.getRequest(),
                    run.getResults(),
                    true,
                    SYNTHETIC_DATA_WARNING,
                    run.getCreatedAt());
        }
    }

}
