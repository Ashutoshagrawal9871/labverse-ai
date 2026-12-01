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
@Table(name = "synthetic_measurement_runs")
public class SyntheticMeasurementRun {
    @Id
    private UUID id;

    @Column(name = "experiment_id", nullable = false, updatable = false)
    private UUID experimentId;

    @Column(name = "experiment_revision", nullable = false, updatable = false)
    private int experimentRevision;

    @Column(name = "provider_key", nullable = false, length = 64, updatable = false)
    private String providerKey;

    @Column(name = "model_key", nullable = false, length = 128, updatable = false)
    private String modelKey;

    @Column(name = "adapter_version", nullable = false, length = 32, updatable = false)
    private String adapterVersion;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb", updatable = false)
    private MeasurementGenerationDtos.RunRequest request;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb", updatable = false)
    private SyntheticMeasurementProvider.GeneratedDataset results;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SyntheticMeasurementRun() {
    }

    public SyntheticMeasurementRun(
            UUID experimentId,
            int experimentRevision,
            String providerKey,
            String modelKey,
            String adapterVersion,
            MeasurementGenerationDtos.RunRequest request,
            SyntheticMeasurementProvider.GeneratedDataset results) {
        this.experimentId = experimentId;
        this.experimentRevision = experimentRevision;
        this.providerKey = providerKey;
        this.modelKey = modelKey;
        this.adapterVersion = adapterVersion;
        this.request = request;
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

    public String getProviderKey() {
        return providerKey;
    }

    public String getModelKey() {
        return modelKey;
    }

    public String getAdapterVersion() {
        return adapterVersion;
    }

    public MeasurementGenerationDtos.RunRequest getRequest() {
        return request;
    }

    public SyntheticMeasurementProvider.GeneratedDataset getResults() {
        return results;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
