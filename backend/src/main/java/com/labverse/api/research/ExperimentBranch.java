package com.labverse.api.research;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "experiment_branches")
public class ExperimentBranch {
    @Id
    private UUID id;

    @Column(name = "project_id", nullable = false, updatable = false)
    private UUID projectId;

    @Column(name = "source_experiment_id", nullable = false, updatable = false)
    private UUID sourceExperimentId;

    @Column(name = "source_revision_number", nullable = false, updatable = false)
    private int sourceRevisionNumber;

    @Column(name = "branch_experiment_id", nullable = false, updatable = false, unique = true)
    private UUID branchExperimentId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ExperimentBranch() {
    }

    public ExperimentBranch(
            UUID projectId,
            UUID sourceExperimentId,
            int sourceRevisionNumber,
            UUID branchExperimentId) {
        this.projectId = projectId;
        this.sourceExperimentId = sourceExperimentId;
        this.sourceRevisionNumber = sourceRevisionNumber;
        this.branchExperimentId = branchExperimentId;
    }

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getProjectId() {
        return projectId;
    }

    public UUID getSourceExperimentId() {
        return sourceExperimentId;
    }

    public int getSourceRevisionNumber() {
        return sourceRevisionNumber;
    }

    public UUID getBranchExperimentId() {
        return branchExperimentId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
