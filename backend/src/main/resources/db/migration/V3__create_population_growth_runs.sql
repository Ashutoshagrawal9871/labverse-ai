CREATE TABLE population_growth_runs (
    id UUID PRIMARY KEY,
    experiment_id UUID NOT NULL,
    experiment_revision INTEGER NOT NULL,
    model_key VARCHAR(64) NOT NULL,
    model_version VARCHAR(32) NOT NULL,
    parameters JSONB NOT NULL,
    results JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_population_growth_runs_experiment_revision
        FOREIGN KEY (experiment_id, experiment_revision)
        REFERENCES experiment_revisions (experiment_id, revision_number)
        ON DELETE CASCADE
);

CREATE INDEX ix_population_growth_runs_experiment_created
    ON population_growth_runs (experiment_id, created_at DESC);
