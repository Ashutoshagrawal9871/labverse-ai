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
@Table(name = "robot_arm_simulation_runs")
public class RobotArmSimulationRun {
    @Id
    private UUID id;

    @Column(name = "design_id", nullable = false, updatable = false)
    private UUID designId;

    @Column(name = "design_revision", nullable = false, updatable = false)
    private int designRevision;

    @Column(name = "model_key", nullable = false, length = 64, updatable = false)
    private String modelKey;

    @Column(name = "model_version", nullable = false, length = 32, updatable = false)
    private String modelVersion;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb", updatable = false)
    private RobotArmModel.SimulationRequest parameters;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb", updatable = false)
    private RobotArmModel.Output results;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected RobotArmSimulationRun() {
    }

    public RobotArmSimulationRun(
            UUID designId,
            int designRevision,
            String modelKey,
            String modelVersion,
            RobotArmModel.SimulationRequest parameters,
            RobotArmModel.Output results) {
        this.designId = designId;
        this.designRevision = designRevision;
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

    public UUID getDesignId() {
        return designId;
    }

    public int getDesignRevision() {
        return designRevision;
    }

    public String getModelKey() {
        return modelKey;
    }

    public String getModelVersion() {
        return modelVersion;
    }

    public RobotArmModel.SimulationRequest getParameters() {
        return parameters;
    }

    public RobotArmModel.Output getResults() {
        return results;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
