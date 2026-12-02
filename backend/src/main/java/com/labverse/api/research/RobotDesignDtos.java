package com.labverse.api.research;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class RobotDesignDtos {
    private RobotDesignDtos() {
    }

    public record SaveRequest(
            @NotBlank @Size(max = 120) String title,
            @NotBlank @Size(max = 4_000) String naturalLanguageSpecification,
            @NotNull @Valid RobotArmModel.DesignParameters parameters,
            @Size(max = 2_048) String sourceRepositoryUrl,
            @Size(max = 80) String sourceLicense) {
    }

    public record SimulationRequest(@NotNull @Valid RobotArmModel.SimulationRequest parameters) {
    }

    public record Summary(
            UUID id,
            int currentRevision,
            String title,
            String naturalLanguageSpecification,
            Instant createdAt,
            Instant updatedAt) {
        static Summary from(RobotDesign design, RobotDesignRevision revision) {
            return new Summary(
                    design.getId(),
                    design.getCurrentRevision(),
                    revision.getTitle(),
                    revision.getNaturalLanguageSpecification(),
                    design.getCreatedAt(),
                    design.getUpdatedAt());
        }
    }

    public record Revision(
            UUID designId,
            int revisionNumber,
            String title,
            String naturalLanguageSpecification,
            RobotArmModel.DesignParameters parameters,
            String sourceRepositoryUrl,
            String sourceLicense,
            RobotArmModel.Feasibility feasibility,
            String feasibilityModelVersion,
            Instant createdAt) {
        static Revision from(RobotDesignRevision revision) {
            return new Revision(
                    revision.getDesignId(),
                    revision.getRevisionNumber(),
                    revision.getTitle(),
                    revision.getNaturalLanguageSpecification(),
                    revision.getParameters(),
                    revision.getSourceRepositoryUrl(),
                    revision.getSourceLicense(),
                    revision.getFeasibility(),
                    revision.getFeasibilityModelVersion(),
                    revision.getCreatedAt());
        }
    }

    public record History(List<Revision> revisions) {
    }

    public record RunSummary(
            UUID id,
            int designRevision,
            String modelKey,
            String modelVersion,
            int sampleCount,
            boolean torqueWithinRating,
            Instant createdAt) {
        static RunSummary from(RobotArmSimulationRun run) {
            return new RunSummary(
                    run.getId(),
                    run.getDesignRevision(),
                    run.getModelKey(),
                    run.getModelVersion(),
                    run.getResults().samples().size(),
                    run.getResults().torqueWithinRating(),
                    run.getCreatedAt());
        }
    }

    public record RunResponse(
            UUID id,
            UUID designId,
            int designRevision,
            String modelKey,
            String modelVersion,
            RobotArmModel.SimulationRequest parameters,
            RobotArmModel.Output results,
            Instant createdAt) {
        static RunResponse from(RobotArmSimulationRun run) {
            return new RunResponse(
                    run.getId(),
                    run.getDesignId(),
                    run.getDesignRevision(),
                    run.getModelKey(),
                    run.getModelVersion(),
                    run.getParameters(),
                    run.getResults(),
                    run.getCreatedAt());
        }
    }
}
