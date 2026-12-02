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
            ProjectRole role,
            Instant createdAt,
            Instant updatedAt) {
        static Response from(ResearchProject project, ProjectRole role) {
            return new Response(
                    project.getId(),
                    project.getTitle(),
                    project.getDescription(),
                    project.getStatus(),
                    role,
                    project.getCreatedAt(),
                    project.getUpdatedAt());
        }
    }
}
