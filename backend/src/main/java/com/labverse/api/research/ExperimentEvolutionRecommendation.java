package com.labverse.api.research;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "experiment_evolution_recommendations")
public class ExperimentEvolutionRecommendation {
    @Id
    private UUID id;

    @Column(name = "project_id", nullable = false, updatable = false)
    private UUID projectId;

    @Column(name = "source_experiment_id", nullable = false, updatable = false)
    private UUID sourceExperimentId;

    @Column(name = "source_revision_number", nullable = false, updatable = false)
    private int sourceRevisionNumber;

    @Column(nullable = false, length = 120, updatable = false)
    private String title;

    @Column(nullable = false, length = 2000, updatable = false)
    private String rationale;

    @Column(name = "provider_key", nullable = false, length = 64, updatable = false)
    private String providerKey;

    @Column(name = "model_key", nullable = false, length = 128, updatable = false)
    private String modelKey;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "proposed_specification", nullable = false, columnDefinition = "jsonb", updatable = false)
    private ExperimentSpecification proposedSpecification;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RecommendationStatus status = RecommendationStatus.PENDING;

    @Column(name = "branch_experiment_id")
    private UUID branchExperimentId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "handled_at")
    private Instant handledAt;

    @Version
    @Column(name = "lock_version", nullable = false)
    private long lockVersion;

    protected ExperimentEvolutionRecommendation() {
    }

    public ExperimentEvolutionRecommendation(
            UUID projectId,
            UUID sourceExperimentId,
            int sourceRevisionNumber,
            String title,
            String rationale,
            String providerKey,
            String modelKey,
            ExperimentSpecification proposedSpecification) {
        this.projectId = projectId;
        this.sourceExperimentId = sourceExperimentId;
        this.sourceRevisionNumber = sourceRevisionNumber;
        this.title = title;
        this.rationale = rationale;
        this.providerKey = providerKey;
        this.modelKey = modelKey;
        this.proposedSpecification = proposedSpecification;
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

    public String getTitle() {
        return title;
    }

    public String getRationale() {
        return rationale;
    }

    public String getProviderKey() {
        return providerKey;
    }

    public String getModelKey() {
        return modelKey;
    }

    public ExperimentSpecification getProposedSpecification() {
        return proposedSpecification;
    }

    public RecommendationStatus getStatus() {
        return status;
    }

    public UUID getBranchExperimentId() {
        return branchExperimentId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getHandledAt() {
        return handledAt;
    }

    public void approve(UUID branchExperimentId) {
        this.status = RecommendationStatus.APPROVED;
        this.branchExperimentId = branchExperimentId;
        this.handledAt = Instant.now();
    }

    public void dismiss() {
        this.status = RecommendationStatus.DISMISSED;
        this.handledAt = Instant.now();
    }

    public enum RecommendationStatus {
        PENDING,
        APPROVED,
        DISMISSED
    }
}
