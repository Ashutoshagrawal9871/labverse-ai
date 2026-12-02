CREATE TABLE research_paper_drafts (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES research_projects (id) ON DELETE CASCADE,
    experiment_id UUID NOT NULL REFERENCES research_experiments (id) ON DELETE CASCADE,
    experiment_revision INTEGER NOT NULL CHECK (experiment_revision >= 1),
    current_revision INTEGER NOT NULL DEFAULT 1 CHECK (current_revision >= 1),
    source_snapshots JSONB NOT NULL DEFAULT '[]'::jsonb,
    title VARCHAR(160) NOT NULL,
    manuscript_markdown TEXT NOT NULL,
    ai_provider_key VARCHAR(64),
    ai_model_key VARCHAR(128),
    lock_version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX ix_research_paper_drafts_experiment_updated
    ON research_paper_drafts (experiment_id, updated_at DESC);

CREATE TABLE research_paper_revisions (
    id UUID PRIMARY KEY,
    draft_id UUID NOT NULL REFERENCES research_paper_drafts (id) ON DELETE CASCADE,
    revision_number INTEGER NOT NULL CHECK (revision_number >= 1),
    title VARCHAR(160) NOT NULL,
    manuscript_markdown TEXT NOT NULL,
    ai_provider_key VARCHAR(64),
    ai_model_key VARCHAR(128),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_research_paper_revision UNIQUE (draft_id, revision_number)
);

CREATE INDEX ix_research_paper_revisions_draft
    ON research_paper_revisions (draft_id, revision_number DESC);
