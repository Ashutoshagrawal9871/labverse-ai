CREATE TABLE project_collaborators (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES research_projects(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    role VARCHAR(24) NOT NULL,
    invited_by UUID NOT NULL REFERENCES app_users(id),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_project_collaborators_project_user UNIQUE (project_id, user_id),
    CONSTRAINT ck_project_collaborators_role CHECK (
        role IN ('ADMIN', 'EDITOR', 'EXPERIMENT_RUNNER', 'REVIEWER', 'VIEWER')
    )
);

CREATE INDEX ix_project_collaborators_user_project
    ON project_collaborators (user_id, project_id);

CREATE TABLE collaboration_invitations (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES research_projects(id) ON DELETE CASCADE,
    invitee_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    invited_by UUID NOT NULL REFERENCES app_users(id),
    role VARCHAR(24) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL,
    responded_at TIMESTAMPTZ,
    CONSTRAINT ck_collaboration_invitations_role CHECK (
        role IN ('ADMIN', 'EDITOR', 'EXPERIMENT_RUNNER', 'REVIEWER', 'VIEWER')
    ),
    CONSTRAINT ck_collaboration_invitations_status CHECK (
        status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'REVOKED')
    )
);

CREATE INDEX ix_collaboration_invitations_invitee_status
    ON collaboration_invitations (invitee_id, status, created_at DESC);

CREATE UNIQUE INDEX uq_collaboration_invitations_pending
    ON collaboration_invitations (project_id, invitee_id)
    WHERE status = 'PENDING';

CREATE TABLE project_comments (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES research_projects(id) ON DELETE CASCADE,
    author_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    body VARCHAR(4000) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_project_comments_body CHECK (length(trim(body)) > 0)
);

CREATE INDEX ix_project_comments_project_created
    ON project_comments (project_id, created_at);
