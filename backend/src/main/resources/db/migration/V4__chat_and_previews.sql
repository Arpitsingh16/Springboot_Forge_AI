-- V4: AI chat sessions, messages, and live previews

CREATE TABLE chat_sessions (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id),
    title VARCHAR(200) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at TIMESTAMPTZ NULL
);

CREATE INDEX idx_chat_sessions_project_active
    ON chat_sessions (project_id, updated_at DESC)
    WHERE deleted_at IS NULL;

CREATE TABLE chat_messages (
    id BIGSERIAL PRIMARY KEY,
    chat_session_id BIGINT NOT NULL REFERENCES chat_sessions(id) ON DELETE CASCADE,
    role VARCHAR(20) NOT NULL,
    content TEXT NOT NULL,
    tool_calls JSONB NULL,
    tokens_used INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_chat_messages_role CHECK (role IN ('USER', 'ASSISTANT', 'SYSTEM', 'TOOL')),
    CONSTRAINT chk_chat_messages_tokens CHECK (tokens_used >= 0)
);

CREATE INDEX idx_chat_messages_session_created ON chat_messages (chat_session_id, created_at ASC);

CREATE TABLE previews (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    namespace VARCHAR(128) NULL,
    pod_name VARCHAR(128) NULL,
    preview_url VARCHAR(512) NULL,
    status VARCHAR(24) NOT NULL,
    started_at TIMESTAMPTZ NULL,
    terminated_at TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_previews_status CHECK (status IN ('CREATING', 'RUNNING', 'FAILED', 'TERMINATED'))
);

CREATE INDEX idx_previews_project_status ON previews (project_id, status);
