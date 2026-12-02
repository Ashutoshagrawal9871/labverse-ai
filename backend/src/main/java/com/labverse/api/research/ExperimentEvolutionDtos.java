package com.labverse.api.research;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ExperimentEvolutionDtos {
    public static final String COMPARISON_WARNING =
            "These are synthetic datasets, not real observations. Compare only similar methods; no significance test is performed.";

    private ExperimentEvolutionDtos() {
    }

    public record GenerateRequest(boolean confirmExternalProcessing) {
    }

    public record BranchRequest(
            @NotNull UUID sourceExperimentId,
            @NotNull @Min(1) Integer sourceRevisionNumber,
            @NotBlank @Size(max = 120) String title) {
    }

    public record Availability(boolean available, boolean requiresExternalProcessingConsent, String message) {
    }

    public record History(List<ExperimentSummary> experiments, List<Branch> branches, boolean truncated) {
    }

    public record ExperimentSummary(
            UUID id,
            String title,
            int currentRevision,
            ExperimentSpecification specification,
            Instant updatedAt,
            List<MeasurementSummary> recentMeasurements) {
    }

    public record MeasurementSummary(
            UUID runId,
            int experimentRevision,
            Instant createdAt,
            int observationCount,
            List<VariableMean> numericMeans) {
    }

    public record VariableMean(String name, String unit, double mean) {
    }

    public record Branch(
            UUID sourceExperimentId,
            int sourceRevisionNumber,
            UUID branchExperimentId,
            Instant createdAt) {
        static Branch from(ExperimentBranch branch) {
            return new Branch(
                    branch.getSourceExperimentId(),
                    branch.getSourceRevisionNumber(),
                    branch.getBranchExperimentId(),
                    branch.getCreatedAt());
        }
    }

    public record Recommendation(
            UUID id,
            UUID sourceExperimentId,
            int sourceRevisionNumber,
            String title,
            String rationale,
            String providerKey,
            String modelKey,
            ExperimentSpecification proposedSpecification,
            String status,
            UUID branchExperimentId,
            Instant createdAt,
            Instant handledAt) {
        static Recommendation from(ExperimentEvolutionRecommendation recommendation) {
            return new Recommendation(
                    recommendation.getId(),
                    recommendation.getSourceExperimentId(),
                    recommendation.getSourceRevisionNumber(),
                    recommendation.getTitle(),
                    recommendation.getRationale(),
                    recommendation.getProviderKey(),
                    recommendation.getModelKey(),
                    recommendation.getProposedSpecification(),
                    recommendation.getStatus().name(),
                    recommendation.getBranchExperimentId(),
                    recommendation.getCreatedAt(),
                    recommendation.getHandledAt());
        }
    }

    public record Recommendations(List<Recommendation> recommendations) {
    }

    public record ComparisonRequest(@NotNull UUID leftRunId, @NotNull UUID rightRunId) {
    }

    public record Comparison(
            UUID leftRunId,
            UUID rightRunId,
            int leftExperimentRevision,
            int rightExperimentRevision,
            int leftObservationCount,
            int rightObservationCount,
            List<VariableComparison> variables,
            boolean synthetic,
            String warning) {
    }

    public record VariableComparison(
            String name,
            String unit,
            double leftMean,
            double rightMean,
            double meanDifference,
            Double percentDifference) {
    }

    public record BranchResponse(ExperimentDtos.Response experiment, Branch lineage) {
    }
}
