-- Application schema for the Java R&D collaboration system.
-- AgentStateStore and the sample repo `item` table stay outside this database.

CREATE EXTENSION IF NOT EXISTS pgcrypto;
CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE engineer_account (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    username        varchar(64)  NOT NULL,
    password_hash   varchar(255) NOT NULL,
    display_name    varchar(64)  NOT NULL,
    status          varchar(16)  NOT NULL,
    created_at      timestamptz  NOT NULL DEFAULT now(),
    updated_at      timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uk_engineer_account_username UNIQUE (username),
    CONSTRAINT ck_engineer_account_status CHECK (status IN ('ACTIVE', 'DISABLED'))
);

CREATE TABLE auth_session (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    engineer_id     uuid         NOT NULL REFERENCES engineer_account (id),
    token_hash      varchar(255) NOT NULL,
    expires_at      timestamptz  NOT NULL,
    created_at      timestamptz  NOT NULL DEFAULT now(),
    revoked_at      timestamptz,
    CONSTRAINT uk_auth_session_token_hash UNIQUE (token_hash)
);

CREATE INDEX idx_auth_session_engineer_id ON auth_session (engineer_id);

CREATE TABLE repository_binding (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name            varchar(128) NOT NULL,
    source_type     varchar(16)  NOT NULL,
    local_path      text         NOT NULL,
    default_branch  varchar(128) NOT NULL,
    remote_url      text,
    created_at      timestamptz  NOT NULL DEFAULT now(),
    updated_at      timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT ck_repository_binding_source_type CHECK (source_type IN ('SAMPLE', 'LOCAL'))
);

CREATE TABLE development_request (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    engineer_id     uuid         NOT NULL REFERENCES engineer_account (id),
    repository_id   uuid         NOT NULL REFERENCES repository_binding (id),
    title           varchar(200) NOT NULL,
    raw_request     text         NOT NULL,
    status          varchar(32)  NOT NULL,
    plan_mode       varchar(16)  NOT NULL DEFAULT 'UNDECIDED',
    current_gate    varchar(32)  NOT NULL DEFAULT 'NONE',
    work_branch     varchar(200),
    worktree_path   text,
    base_commit     varchar(64),
    head_commit     varchar(64),
    failure_reason  text,
    created_at      timestamptz  NOT NULL DEFAULT now(),
    updated_at      timestamptz  NOT NULL DEFAULT now(),
    finished_at     timestamptz,
    CONSTRAINT ck_development_request_status CHECK (status IN (
        'SUBMITTED', 'PLANNING', 'WAITING_ENGINEER_REPLY', 'ANSWERING',
        'WAITING_CONFIRM', 'EXECUTING', 'REWORKING',
        'COMPLETED', 'REJECTED', 'FAILED', 'CANCELLED'
    )),
    CONSTRAINT ck_development_request_plan_mode CHECK (plan_mode IN (
        'UNDECIDED', 'DIRECT_ANSWER', 'TASK_PLAN'
    )),
    CONSTRAINT ck_development_request_current_gate CHECK (current_gate IN (
        'NONE', 'CONFIRM', 'ENGINEER_REPLY'
    ))
);

CREATE INDEX idx_development_request_engineer_created
    ON development_request (engineer_id, created_at DESC);

CREATE UNIQUE INDEX uk_development_request_one_active
    ON development_request ((true))
    WHERE status NOT IN ('COMPLETED', 'REJECTED', 'FAILED', 'CANCELLED');

CREATE TABLE active_request_lock (
    lock_key        varchar(32) PRIMARY KEY,
    request_id      uuid        NOT NULL REFERENCES development_request (id),
    locked_at       timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_active_request_lock_key CHECK (lock_key = 'GLOBAL')
);

CREATE TABLE lead_plan (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id          uuid         NOT NULL REFERENCES development_request (id),
    version_no          integer      NOT NULL,
    mode                varchar(16)  NOT NULL,
    summary             text         NOT NULL,
    needs_code_change   boolean      NOT NULL,
    confirm_when_needed boolean      NOT NULL,
    status              varchar(16)  NOT NULL,
    created_at          timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uk_lead_plan_request_version UNIQUE (request_id, version_no),
    CONSTRAINT ck_lead_plan_mode CHECK (mode IN ('DIRECT_ANSWER', 'TASK_PLAN')),
    CONSTRAINT ck_lead_plan_status CHECK (status IN ('DRAFT', 'ACTIVE', 'SUPERSEDED')),
    CONSTRAINT ck_lead_plan_version_no CHECK (version_no >= 1)
);

CREATE UNIQUE INDEX uk_lead_plan_one_active
    ON lead_plan (request_id)
    WHERE status = 'ACTIVE';

CREATE TABLE planned_task (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id          uuid         NOT NULL REFERENCES development_request (id),
    plan_id             uuid         NOT NULL REFERENCES lead_plan (id),
    role                varchar(32)  NOT NULL,
    title               varchar(200) NOT NULL,
    instruction         text         NOT NULL,
    depends_on_task_id  uuid         REFERENCES planned_task (id),
    status              varchar(16)  NOT NULL,
    sort_no             integer      NOT NULL,
    created_at          timestamptz  NOT NULL DEFAULT now(),
    updated_at          timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT ck_planned_task_role CHECK (role IN (
        'REQUIREMENT', 'PRODUCT', 'BACKEND', 'FRONTEND', 'TEST'
    )),
    CONSTRAINT ck_planned_task_status CHECK (status IN (
        'PENDING', 'RUNNING', 'SUCCEEDED', 'FAILED', 'SKIPPED', 'CANCELLED'
    ))
);

CREATE INDEX idx_planned_task_plan_sort ON planned_task (plan_id, sort_no);
CREATE INDEX idx_planned_task_request_id ON planned_task (request_id);

CREATE TABLE collaboration_run (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id          uuid         NOT NULL REFERENCES development_request (id),
    task_id             uuid         REFERENCES planned_task (id),
    role                varchar(32)  NOT NULL,
    attempt_no          integer      NOT NULL,
    status              varchar(16)  NOT NULL,
    agent_user_id       varchar(64)  NOT NULL,
    agent_session_id    varchar(128) NOT NULL,
    input_summary       text,
    output_summary      text,
    error_message       text,
    started_at          timestamptz,
    finished_at         timestamptz,
    CONSTRAINT uk_collaboration_run_attempt UNIQUE (request_id, role, attempt_no),
    CONSTRAINT ck_collaboration_run_role CHECK (role IN (
        'LEAD', 'REQUIREMENT', 'PRODUCT', 'BACKEND', 'FRONTEND', 'TEST'
    )),
    CONSTRAINT ck_collaboration_run_status CHECK (status IN (
        'PENDING', 'RUNNING', 'SUCCEEDED', 'FAILED', 'SKIPPED'
    )),
    CONSTRAINT ck_collaboration_run_attempt_no CHECK (attempt_no >= 1)
);

CREATE INDEX idx_collaboration_run_task_id ON collaboration_run (task_id);

CREATE TABLE artifact (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id      uuid         NOT NULL REFERENCES development_request (id),
    run_id          uuid         REFERENCES collaboration_run (id),
    artifact_type   varchar(32)  NOT NULL,
    version_no      integer      NOT NULL,
    status          varchar(16)  NOT NULL,
    title           varchar(200) NOT NULL,
    content_md      text         NOT NULL,
    extra_json      jsonb,
    created_at      timestamptz  NOT NULL DEFAULT now(),
    confirmed_at    timestamptz,
    CONSTRAINT uk_artifact_request_type_version UNIQUE (request_id, artifact_type, version_no),
    CONSTRAINT ck_artifact_type CHECK (artifact_type IN (
        'LEAD_PLAN', 'DIRECT_ANSWER', 'REQUIREMENT_CLARIFICATION', 'PRODUCT_PLAN',
        'BACKEND_CHANGE', 'FRONTEND_CHANGE', 'TEST_REPORT', 'CHANGE_SUMMARY', 'DIFF'
    )),
    CONSTRAINT ck_artifact_status CHECK (status IN (
        'DRAFT', 'CONFIRMED', 'SUPERSEDED', 'REJECTED'
    )),
    CONSTRAINT ck_artifact_version_no CHECK (version_no >= 1)
);

CREATE INDEX idx_artifact_request_type_version
    ON artifact (request_id, artifact_type, version_no DESC);

CREATE TABLE confirmation_gate (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id          uuid         NOT NULL REFERENCES development_request (id),
    gate_type           varchar(32)  NOT NULL,
    reason              text         NOT NULL,
    artifact_id         uuid         REFERENCES artifact (id),
    status              varchar(16)  NOT NULL,
    engineer_id         uuid         REFERENCES engineer_account (id),
    comment             text,
    edited_content_md   text,
    created_at          timestamptz  NOT NULL DEFAULT now(),
    decided_at          timestamptz,
    CONSTRAINT ck_confirmation_gate_type CHECK (gate_type IN (
        'PLAN', 'CHANGE', 'DECISION', 'ENGINEER_REPLY'
    )),
    CONSTRAINT ck_confirmation_gate_status CHECK (status IN (
        'PENDING', 'CONFIRMED', 'REJECTED', 'EDITED_CONFIRMED'
    ))
);

CREATE UNIQUE INDEX uk_confirmation_gate_one_pending
    ON confirmation_gate (request_id)
    WHERE status = 'PENDING';

CREATE INDEX idx_confirmation_gate_request_id ON confirmation_gate (request_id);

CREATE TABLE workspace_snapshot (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id          uuid         NOT NULL REFERENCES development_request (id),
    worktree_path       text         NOT NULL,
    work_branch         varchar(200) NOT NULL,
    base_commit         varchar(64)  NOT NULL,
    head_commit         varchar(64),
    commit_message      text,
    pushed              boolean      NOT NULL DEFAULT false,
    pull_request_url    text,
    created_at          timestamptz  NOT NULL DEFAULT now(),
    updated_at          timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uk_workspace_snapshot_request UNIQUE (request_id)
);

CREATE TABLE test_execution (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id      uuid         NOT NULL REFERENCES development_request (id),
    run_id          uuid         REFERENCES collaboration_run (id),
    command         text         NOT NULL,
    status          varchar(16)  NOT NULL,
    exit_code       integer,
    log_excerpt     text,
    log_path        text,
    started_at      timestamptz  NOT NULL DEFAULT now(),
    finished_at     timestamptz,
    CONSTRAINT ck_test_execution_status CHECK (status IN (
        'RUNNING', 'PASSED', 'FAILED', 'ERROR'
    ))
);

CREATE INDEX idx_test_execution_request_started
    ON test_execution (request_id, started_at DESC);

CREATE TABLE memory_entry (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    engineer_id         uuid         NOT NULL REFERENCES engineer_account (id),
    request_id          uuid         REFERENCES development_request (id),
    memory_type         varchar(32)  NOT NULL,
    content             text         NOT NULL,
    source_artifact_id  uuid         REFERENCES artifact (id),
    created_at          timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT ck_memory_entry_type CHECK (memory_type IN (
        'PREFERENCE', 'CONFIRMED_PRACTICE', 'REQUEST_OUTCOME'
    ))
);

CREATE INDEX idx_memory_entry_engineer_created
    ON memory_entry (engineer_id, created_at DESC);

CREATE TABLE knowledge_document (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    repository_id   uuid         NOT NULL REFERENCES repository_binding (id),
    path            text         NOT NULL,
    title           varchar(200) NOT NULL,
    content_hash    varchar(64)  NOT NULL,
    updated_at      timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uk_knowledge_document_repo_path UNIQUE (repository_id, path)
);

CREATE TABLE knowledge_chunk (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    document_id     uuid         NOT NULL REFERENCES knowledge_document (id) ON DELETE CASCADE,
    chunk_no        integer      NOT NULL,
    content         text         NOT NULL,
    embedding       vector,
    metadata_json   jsonb,
    CONSTRAINT uk_knowledge_chunk_document_no UNIQUE (document_id, chunk_no),
    CONSTRAINT ck_knowledge_chunk_no CHECK (chunk_no >= 0)
);

CREATE TABLE tool_invocation (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id      uuid         NOT NULL REFERENCES development_request (id),
    run_id          uuid         REFERENCES collaboration_run (id),
    tool_name       varchar(128) NOT NULL,
    arguments_json  jsonb,
    result_status   varchar(16)  NOT NULL,
    result_excerpt  text,
    started_at      timestamptz  NOT NULL DEFAULT now(),
    finished_at     timestamptz,
    CONSTRAINT ck_tool_invocation_result_status CHECK (result_status IN (
        'SUCCEEDED', 'FAILED', 'DENIED'
    ))
);

CREATE INDEX idx_tool_invocation_request_started
    ON tool_invocation (request_id, started_at DESC);

CREATE TABLE audit_log (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    engineer_id     uuid,
    request_id      uuid,
    action          varchar(64)  NOT NULL,
    detail_json     jsonb,
    created_at      timestamptz  NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_log_request_created ON audit_log (request_id, created_at DESC);
CREATE INDEX idx_audit_log_engineer_created ON audit_log (engineer_id, created_at DESC);

CREATE OR REPLACE FUNCTION set_updated_at()
RETURNS trigger AS $$
BEGIN
    NEW.updated_at = now();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_engineer_account_updated_at
    BEFORE UPDATE ON engineer_account
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TRIGGER trg_repository_binding_updated_at
    BEFORE UPDATE ON repository_binding
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TRIGGER trg_development_request_updated_at
    BEFORE UPDATE ON development_request
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TRIGGER trg_planned_task_updated_at
    BEFORE UPDATE ON planned_task
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TRIGGER trg_workspace_snapshot_updated_at
    BEFORE UPDATE ON workspace_snapshot
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TRIGGER trg_knowledge_document_updated_at
    BEFORE UPDATE ON knowledge_document
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
