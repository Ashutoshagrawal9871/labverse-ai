CREATE TABLE robot_designs (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES research_projects (id) ON DELETE CASCADE,
    current_revision INTEGER NOT NULL CHECK (current_revision >= 1),
    lock_version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX ix_robot_designs_project_updated
    ON robot_designs (project_id, updated_at DESC);

CREATE TABLE robot_design_revisions (
    id UUID PRIMARY KEY,
    design_id UUID NOT NULL REFERENCES robot_designs (id) ON DELETE CASCADE,
    revision_number INTEGER NOT NULL CHECK (revision_number >= 1),
    title VARCHAR(120) NOT NULL,
    natural_language_specification VARCHAR(4000) NOT NULL,
    parameters JSONB NOT NULL,
    feasibility JSONB NOT NULL,
    feasibility_model_version VARCHAR(32) NOT NULL,
    source_repository_url VARCHAR(2048),
    source_license VARCHAR(80),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_robot_design_revision UNIQUE (design_id, revision_number),
    CONSTRAINT ck_robot_design_source_license
        CHECK (source_repository_url IS NULL OR source_license IS NOT NULL)
);

CREATE INDEX ix_robot_design_revisions_design_version
    ON robot_design_revisions (design_id, revision_number DESC);

CREATE TABLE robot_arm_simulation_runs (
    id UUID PRIMARY KEY,
    design_id UUID NOT NULL,
    design_revision INTEGER NOT NULL,
    model_key VARCHAR(64) NOT NULL,
    model_version VARCHAR(32) NOT NULL,
    parameters JSONB NOT NULL,
    results JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_robot_run_design_revision
        FOREIGN KEY (design_id, design_revision)
        REFERENCES robot_design_revisions (design_id, revision_number)
        ON DELETE CASCADE
);

CREATE INDEX ix_robot_runs_design_created
    ON robot_arm_simulation_runs (design_id, created_at DESC);
