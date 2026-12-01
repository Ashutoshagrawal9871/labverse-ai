package com.labverse.api.research;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ExperimentDtos {
    private ExperimentDtos() {
    }

    public record Create(
            @NotBlank @Size(max = 120) String title,
            @NotNull @Valid ExperimentSpecification specification) {
    }

    public record Update(
            @NotBlank @Size(max = 120) String title,
            @NotNull @Valid ExperimentSpecification specification) {
    }

    public record Response(
            UUID id,
            UUID projectId,
            String title,
            ExperimentSpecification specification,
            int currentRevision,
            Instant createdAt,
            Instant updatedAt) {
        static Response from(Experiment experiment) {
            return new Response(
                    experiment.getId(),
                    experiment.getProjectId(),
                    experiment.getTitle(),
                    experiment.getSpecification(),
                    experiment.getCurrentRevision(),
                    experiment.getCreatedAt(),
                    experiment.getUpdatedAt());
        }
    }

    public record Revision(
            int revisionNumber,
            String title,
            ExperimentSpecification specification,
            Instant createdAt) {
        static Revision from(ExperimentRevision revision) {
            return new Revision(
                    revision.getRevisionNumber(),
                    revision.getTitle(),
                    revision.getSpecification(),
                    revision.getCreatedAt());
        }
    }

    public record History(List<Revision> revisions) {
        static History from(List<ExperimentRevision> revisions) {
            return new History(revisions.stream().map(Revision::from).toList());
        }
    }
}
