package com.labverse.api.research;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "population_growth_runs")
public class PopulationGrowthRun {
    @Id
    private UUID id;

    @Column(name = "experiment_id", nullable = false, updatable = false)
    private UUID experimentId;

    @Column(name = "experiment_revision", nullable = false, updatable = false)
    private int experimentRevision;

    @Column(name = "model_key", nullable = false, length = 64, updatable = false)
    private String modelKey;

    @Column(name = "model_version", nullable = false, length = 32, updatable = false)
    private String modelVersion;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb", updatable = false)
    private LogisticPopulationGrowthModel.Parameters parameters;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb", updatable = false)
    private LogisticPopulationGrowthModel.Output results;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PopulationGrowthRun() {
    }

    public PopulationGrowthRun(
            UUID experimentId,
            int experimentRevision,
            String modelKey,
            String modelVersion,
            LogisticPopulationGrowthModel.Parameters parameters,
            LogisticPopulationGrowthModel.Output results) {
        this.experimentId = experimentId;
        this.experimentRevision = experimentRevision;
        this.modelKey = modelKey;
        this.modelVersion = modelVersion;
        this.parameters = parameters;
        this.results = results;
    }

    @PrePersist
    void onCreate() {
        if (id == null) id = UUID.randomUUID();
        createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getExperimentId() {
        return experimentId;
    }

    public int getExperimentRevision() {
        return experimentRevision;
    }

    public String getModelKey() {
        return modelKey;
    }

    public String getModelVersion() {
        return modelVersion;
    }

    public LogisticPopulationGrowthModel.Parameters getParameters() {
        return parameters;
    }

    public LogisticPopulationGrowthModel.Output getResults() {
        return results;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
