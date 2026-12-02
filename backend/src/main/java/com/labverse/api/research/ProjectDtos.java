package com.labverse.api.research;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class ProjectDtos {
    private ProjectDtos() {
    }

    public record Create(
            @NotBlank @Size(max = 120) String title,
            @Size(max = 1000) String description) {
    }

    public record Update(
            @NotBlank @Size(max = 120) String title,
            @Size(max = 1000) String description) {
    }

    public record Response(
            UUID id,
            String title,
            String description,
            ResearchProject.ProjectStatus status,
            Instant createdAt,
            Instant updatedAt) {
        static Response from(ResearchProject project) {
            return new Response(
                    project.getId(),
                    project.getTitle(),
                    project.getDescription(),
                    project.getStatus(),
                    project.getCreatedAt(),
                    project.getUpdatedAt());
        }
    }
}
