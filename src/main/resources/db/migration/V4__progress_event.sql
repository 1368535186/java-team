-- 请求进度事件，供处理台订阅和回放。
CREATE TABLE progress_event (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id  uuid         NOT NULL REFERENCES development_request (id),
    event_type  varchar(32)  NOT NULL,
    payload     text         NOT NULL,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT ck_progress_event_type CHECK (event_type IN (
        'STATUS_CHANGED', 'ROLE_STARTED', 'ROLE_FINISHED',
        'ARTIFACT_CREATED', 'WAITING_CONFIRM', 'FAILED'
    ))
);

CREATE INDEX idx_progress_event_request_created
    ON progress_event (request_id, created_at);
