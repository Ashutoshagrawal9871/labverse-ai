package com.labverse.api.research;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "research_paper_drafts")
public class ResearchPaperDraft {
    @Id
    private UUID id;

    @Column(name = "project_id", nullable = false, updatable = false)
    private UUID projectId;

    @Column(name = "experiment_id", nullable = false, updatable = false)
    private UUID experimentId;

    @Column(name = "experiment_revision", nullable = false, updatable = false)
    private int experimentRevision;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "source_snapshots", nullable = false, columnDefinition = "jsonb", updatable = false)
    private List<ResearchPaperDtos.SourceSnapshot> sourceSnapshots;

    @Column(name = "current_revision", nullable = false)
    private int revisionNumber = 1;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(name = "manuscript_markdown", nullable = false, columnDefinition = "text")
    private String manuscriptMarkdown;

    @Column(name = "ai_provider_key", length = 64)
    private String aiProviderKey;

    @Column(name = "ai_model_key", length = 128)
    private String aiModelKey;

    @Version
    @Column(name = "lock_version", nullable = false)
    private long lockVersion;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ResearchPaperDraft() {
    }

    public ResearchPaperDraft(
            UUID projectId,
            UUID experimentId,
            int experimentRevision,
            List<ResearchPaperDtos.SourceSnapshot> sourceSnapshots,
            String title,
            String manuscriptMarkdown) {
        this.projectId = projectId;
        this.experimentId = experimentId;
        this.experimentRevision = experimentRevision;
        this.sourceSnapshots = List.copyOf(sourceSnapshots);
        this.title = title;
        this.manuscriptMarkdown = manuscriptMarkdown;
    }

    @PrePersist
    void onCreate() {
        if (id == null) id = UUID.randomUUID();
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getProjectId() {
        return projectId;
    }

    public UUID getExperimentId() {
        return experimentId;
    }

    public int getExperimentRevision() {
        return experimentRevision;
    }

    public List<ResearchPaperDtos.SourceSnapshot> getSourceSnapshots() {
        return sourceSnapshots;
    }

    public int getRevisionNumber() {
        return revisionNumber;
    }

    public String getTitle() {
        return title;
    }

    public String getManuscriptMarkdown() {
        return manuscriptMarkdown;
    }

    public String getAiProviderKey() {
        return aiProviderKey;
    }

    public String getAiModelKey() {
        return aiModelKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void update(String title, String manuscriptMarkdown) {
        this.title = title;
        this.manuscriptMarkdown = manuscriptMarkdown;
        revisionNumber++;
    }

    public void updateWithAi(String title, String manuscriptMarkdown, String providerKey, String modelKey) {
        update(title, manuscriptMarkdown);
        aiProviderKey = providerKey;
        aiModelKey = modelKey;
    }

    public void restore(
            String title,
            String manuscriptMarkdown,
            String providerKey,
            String modelKey) {
        update(title, manuscriptMarkdown);
        aiProviderKey = providerKey;
        aiModelKey = modelKey;
    }
}
