CREATE TABLE research_projects (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    title VARCHAR(120) NOT NULL,
    description VARCHAR(1000) NOT NULL DEFAULT '',
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    lock_version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_research_projects_status CHECK (status IN ('ACTIVE', 'ARCHIVED'))
);

CREATE INDEX ix_research_projects_owner_updated
    ON research_projects (owner_id, updated_at DESC);

CREATE TABLE research_experiments (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES research_projects(id) ON DELETE CASCADE,
    title VARCHAR(120) NOT NULL,
    specification JSONB NOT NULL,
    current_revision INTEGER NOT NULL DEFAULT 1,
    lock_version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_research_experiments_revision CHECK (current_revision > 0)
);

CREATE INDEX ix_research_experiments_project_updated
    ON research_experiments (project_id, updated_at DESC);

CREATE TABLE experiment_revisions (
    id UUID PRIMARY KEY,
    experiment_id UUID NOT NULL REFERENCES research_experiments(id) ON DELETE CASCADE,
    revision_number INTEGER NOT NULL,
    title VARCHAR(120) NOT NULL,
    specification JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_experiment_revisions_number UNIQUE (experiment_id, revision_number),
    CONSTRAINT ck_experiment_revisions_number CHECK (revision_number > 0)
);

CREATE INDEX ix_experiment_revisions_history
    ON experiment_revisions (experiment_id, revision_number DESC);
