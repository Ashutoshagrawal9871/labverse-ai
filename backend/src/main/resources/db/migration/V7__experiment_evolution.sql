CREATE TABLE experiment_branches (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES research_projects (id) ON DELETE CASCADE,
    source_experiment_id UUID NOT NULL REFERENCES research_experiments (id) ON DELETE CASCADE,
    source_revision_number INTEGER NOT NULL CHECK (source_revision_number >= 1),
    branch_experiment_id UUID NOT NULL UNIQUE REFERENCES research_experiments (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_experiment_branch_distinct CHECK (source_experiment_id <> branch_experiment_id)
);

CREATE INDEX ix_experiment_branches_source
    ON experiment_branches (project_id, source_experiment_id, created_at DESC);

CREATE TABLE experiment_evolution_recommendations (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES research_projects (id) ON DELETE CASCADE,
    source_experiment_id UUID NOT NULL REFERENCES research_experiments (id) ON DELETE CASCADE,
    source_revision_number INTEGER NOT NULL CHECK (source_revision_number >= 1),
    title VARCHAR(120) NOT NULL,
    rationale VARCHAR(2000) NOT NULL,
    provider_key VARCHAR(64) NOT NULL,
    model_key VARCHAR(128) NOT NULL,
    proposed_specification JSONB NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'DISMISSED')),
    branch_experiment_id UUID UNIQUE REFERENCES research_experiments (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL,
    handled_at TIMESTAMPTZ,
    lock_version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_evolution_recommendation_branch
        CHECK ((status = 'APPROVED' AND branch_experiment_id IS NOT NULL)
            OR (status <> 'APPROVED' AND branch_experiment_id IS NULL))
);

CREATE INDEX ix_evolution_recommendations_project_created
    ON experiment_evolution_recommendations (project_id, created_at DESC);
