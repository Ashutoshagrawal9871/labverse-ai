CREATE TABLE synthetic_measurement_runs (
    id UUID PRIMARY KEY,
    experiment_id UUID NOT NULL,
    experiment_revision INTEGER NOT NULL,
    provider_key VARCHAR(64) NOT NULL,
    model_key VARCHAR(128) NOT NULL,
    adapter_version VARCHAR(32) NOT NULL,
    request JSONB NOT NULL,
    results JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_synthetic_measurements_experiment_revision
        FOREIGN KEY (experiment_id, experiment_revision)
        REFERENCES experiment_revisions (experiment_id, revision_number)
        ON DELETE CASCADE
);

CREATE INDEX ix_synthetic_measurements_experiment_created
    ON synthetic_measurement_runs (experiment_id, created_at DESC);
