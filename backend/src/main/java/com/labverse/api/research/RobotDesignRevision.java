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
@Table(name = "robot_design_revisions")
public class RobotDesignRevision {
    @Id
    private UUID id;

    @Column(name = "design_id", nullable = false, updatable = false)
    private UUID designId;

    @Column(name = "revision_number", nullable = false, updatable = false)
    private int revisionNumber;

    @Column(nullable = false, length = 120, updatable = false)
    private String title;

    @Column(name = "natural_language_specification", nullable = false, length = 4_000, updatable = false)
    private String naturalLanguageSpecification;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb", updatable = false)
    private RobotArmModel.DesignParameters parameters;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb", updatable = false)
    private RobotArmModel.Feasibility feasibility;

    @Column(name = "feasibility_model_version", nullable = false, length = 32, updatable = false)
    private String feasibilityModelVersion;

    @Column(name = "source_repository_url", length = 2_048, updatable = false)
    private String sourceRepositoryUrl;

    @Column(name = "source_license", length = 80, updatable = false)
    private String sourceLicense;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected RobotDesignRevision() {
    }

    public RobotDesignRevision(
            UUID designId,
            int revisionNumber,
            String title,
            String naturalLanguageSpecification,
            RobotArmModel.DesignParameters parameters,
            RobotArmModel.Feasibility feasibility,
            String feasibilityModelVersion,
            String sourceRepositoryUrl,
            String sourceLicense) {
        this.designId = designId;
        this.revisionNumber = revisionNumber;
        this.title = title;
        this.naturalLanguageSpecification = naturalLanguageSpecification;
        this.parameters = parameters;
        this.feasibility = feasibility;
        this.feasibilityModelVersion = feasibilityModelVersion;
        this.sourceRepositoryUrl = sourceRepositoryUrl;
        this.sourceLicense = sourceLicense;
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

    public int getRevisionNumber() {
        return revisionNumber;
    }

    public String getTitle() {
        return title;
    }

    public String getNaturalLanguageSpecification() {
        return naturalLanguageSpecification;
    }

    public RobotArmModel.DesignParameters getParameters() {
        return parameters;
    }

    public RobotArmModel.Feasibility getFeasibility() {
        return feasibility;
    }

    public String getFeasibilityModelVersion() {
        return feasibilityModelVersion;
    }

    public String getSourceRepositoryUrl() {
        return sourceRepositoryUrl;
    }

    public String getSourceLicense() {
        return sourceLicense;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
