package com.labverse.api.research;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import jakarta.validation.Valid;

public final class ResearchPaperDtos {
    private ResearchPaperDtos() {
    }

    public record SourceSelection(
            @NotNull ResearchPaperSourceType type,
            @NotNull UUID runId) {
    }

    public record CreateRequest(@NotNull @Size(max = 12) List<@Valid SourceSelection> sources) {
    }

    public record UpdateRequest(
            @NotBlank @Size(max = 160) String title,
            @NotBlank @Size(max = 400000) String manuscriptMarkdown,
            @Min(1) int expectedRevision) {
    }

    public record GenerateRequest(boolean confirmExternalProcessing) {
    }

    public record RestoreRequest(@Min(1) int expectedRevision) {
    }

    public record GenerationAvailability(
            boolean available,
            boolean requiresExternalProcessingConsent,
            String message) {
    }

    public record SourceOption(
            ResearchPaperSourceType type,
            UUID runId,
            String label,
            int sourceRevision,
            String providerKey,
            String modelKey,
            String modelVersion,
            String adapterVersion,
            boolean synthetic,
            Instant createdAt) {
    }

    public record SourceSnapshot(
            ResearchPaperSourceType type,
            UUID runId,
            String label,
            int sourceRevision,
            String providerKey,
            String modelKey,
            String modelVersion,
            String adapterVersion,
            boolean synthetic,
            Instant createdAt,
            String resultSummary,
            String tableMarkdown,
            FigureData figure) {
    }

    public record FigureData(
            String title,
            String xAxisLabel,
            String yAxisLabel,
            List<FigureSeries> series) {
    }

    public record FigureSeries(String name, List<FigurePoint> points) {
    }

    public record FigurePoint(double x, double y) {
    }

    public record GeneratedSections(
            String abstractText,
            String introduction,
            String discussion,
            String uncertainty,
            String limitations,
            String conclusion) {
    }

    public record Summary(
            UUID id,
            String title,
            int revisionNumber,
            int experimentRevision,
            int sourceCount,
            boolean aiAssisted,
            Instant createdAt,
            Instant updatedAt) {
        static Summary from(ResearchPaperDraft draft) {
            return new Summary(
                    draft.getId(),
                    draft.getTitle(),
                    draft.getRevisionNumber(),
                    draft.getExperimentRevision(),
                    draft.getSourceSnapshots().size(),
                    draft.getAiProviderKey() != null,
                    draft.getCreatedAt(),
                    draft.getUpdatedAt());
        }
    }

    public record Response(
            UUID id,
            UUID projectId,
            UUID experimentId,
            String title,
            int revisionNumber,
            int experimentRevision,
            int sourceCount,
            boolean aiAssisted,
            List<SourceSnapshot> sourceSnapshots,
            String aiProviderKey,
            String aiModelKey,
            String manuscriptMarkdown,
            Instant createdAt,
            Instant updatedAt) {
        static Response from(ResearchPaperDraft draft) {
            return new Response(
                    draft.getId(),
                    draft.getProjectId(),
                    draft.getExperimentId(),
                    draft.getTitle(),
                    draft.getRevisionNumber(),
                    draft.getExperimentRevision(),
                    draft.getSourceSnapshots().size(),
                    draft.getAiProviderKey() != null,
                    draft.getSourceSnapshots(),
                    draft.getAiProviderKey(),
                    draft.getAiModelKey(),
                    draft.getManuscriptMarkdown(),
                    draft.getCreatedAt(),
                    draft.getUpdatedAt());
        }
    }

    public record RevisionSummary(
            int revisionNumber,
            String title,
            boolean aiAssisted,
            Instant createdAt) {
        static RevisionSummary from(ResearchPaperRevision revision) {
            return new RevisionSummary(
                    revision.getRevisionNumber(),
                    revision.getTitle(),
                    revision.getAiProviderKey() != null,
                    revision.getCreatedAt());
        }
    }

    public record RevisionHistory(List<RevisionSummary> revisions) {
    }
}
