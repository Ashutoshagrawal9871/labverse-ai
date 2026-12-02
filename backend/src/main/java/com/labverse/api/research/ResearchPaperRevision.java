package com.labverse.api.research;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "research_paper_revisions")
public class ResearchPaperRevision {
    @Id
    private UUID id;

    @Column(name = "draft_id", nullable = false, updatable = false)
    private UUID draftId;

    @Column(name = "revision_number", nullable = false, updatable = false)
    private int revisionNumber;

    @Column(nullable = false, length = 160, updatable = false)
    private String title;

    @Column(name = "manuscript_markdown", nullable = false, columnDefinition = "text", updatable = false)
    private String manuscriptMarkdown;

    @Column(name = "ai_provider_key", length = 64, updatable = false)
    private String aiProviderKey;

    @Column(name = "ai_model_key", length = 128, updatable = false)
    private String aiModelKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ResearchPaperRevision() {
    }

    public ResearchPaperRevision(
            UUID draftId,
            int revisionNumber,
            String title,
            String manuscriptMarkdown,
            String aiProviderKey,
            String aiModelKey) {
        this.draftId = draftId;
        this.revisionNumber = revisionNumber;
        this.title = title;
        this.manuscriptMarkdown = manuscriptMarkdown;
        this.aiProviderKey = aiProviderKey;
        this.aiModelKey = aiModelKey;
    }

    @PrePersist
    void onCreate() {
        if (id == null) id = UUID.randomUUID();
        createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getDraftId() {
        return draftId;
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
}
