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
@Table(name = "experiment_revisions")
public class ExperimentRevision {
    @Id
    private UUID id;

    @Column(name = "experiment_id", nullable = false, updatable = false)
    private UUID experimentId;

    @Column(name = "revision_number", nullable = false, updatable = false)
    private int revisionNumber;

    @Column(nullable = false, length = 120, updatable = false)
    private String title;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb", updatable = false)
    private ExperimentSpecification specification;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ExperimentRevision() {
    }

    public ExperimentRevision(
            UUID experimentId,
            int revisionNumber,
            String title,
            ExperimentSpecification specification) {
        this.experimentId = experimentId;
        this.revisionNumber = revisionNumber;
        this.title = title;
        this.specification = specification;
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

    public int getRevisionNumber() {
        return revisionNumber;
    }

    public String getTitle() {
        return title;
    }

    public ExperimentSpecification getSpecification() {
        return specification;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
