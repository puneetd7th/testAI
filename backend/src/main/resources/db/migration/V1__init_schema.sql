-- V1__init_schema.sql
-- SentryAI initial schema — PostgreSQL + pgvector extension

-- Enable pgvector
CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- ── Users ──────────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS users (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    email           VARCHAR(255) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    display_name    VARCHAR(100) NOT NULL,
    role            VARCHAR(20)  NOT NULL DEFAULT 'USER',
    enabled         BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_users_email ON users(email);

-- Default admin user (password: Admin@1234 — change immediately!)
INSERT INTO users (email, password_hash, display_name, role)
VALUES (
    'admin@sentryai.com',
    '$2a$12$7fGKBXKZ.KHPU7UBh4QK2.zfWKpXqhbkOuWUf8XCl/8hD0HL7aSEe',
    'SentryAI Admin',
    'ADMIN'
) ON CONFLICT (email) DO NOTHING;

-- ── Chat Sessions ──────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS chat_sessions (
    id                UUID        PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id           UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title             VARCHAR(255) NOT NULL DEFAULT 'New Chat',
    provider_override VARCHAR(50),
    message_count     INT         NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_sessions_user_id    ON chat_sessions(user_id);
CREATE INDEX idx_sessions_updated_at ON chat_sessions(updated_at DESC);

-- ── Chat Messages ──────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS chat_messages (
    id             UUID        PRIMARY KEY DEFAULT uuid_generate_v4(),
    session_id     UUID        NOT NULL REFERENCES chat_sessions(id) ON DELETE CASCADE,
    role           VARCHAR(20) NOT NULL CHECK (role IN ('SYSTEM','USER','ASSISTANT')),
    content        TEXT        NOT NULL,
    tool_calls_json TEXT,
    rag_sources_json TEXT,
    token_count    INT,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_messages_session_id ON chat_messages(session_id);
CREATE INDEX idx_messages_created_at ON chat_messages(created_at);

-- ── LLM Provider Configs ───────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS llm_provider_configs (
    id                UUID        PRIMARY KEY DEFAULT uuid_generate_v4(),
    provider_name     VARCHAR(50) NOT NULL UNIQUE,
    display_name      VARCHAR(100) NOT NULL,
    encrypted_api_key TEXT,
    endpoint_url      TEXT,
    model_name        VARCHAR(100),
    deployment_name   VARCHAR(100),
    temperature       DOUBLE PRECISION DEFAULT 0.7,
    max_tokens        INT          DEFAULT 4096,
    active            BOOLEAN      NOT NULL DEFAULT FALSE,
    enabled           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- Seed default OpenAI config
INSERT INTO llm_provider_configs (provider_name, display_name, model_name, active, enabled)
VALUES ('OPENAI', 'OpenAI GPT-4o', 'gpt-4o', TRUE, TRUE)
ON CONFLICT (provider_name) DO NOTHING;

INSERT INTO llm_provider_configs (provider_name, display_name, model_name, active, enabled)
VALUES ('OLLAMA', 'Ollama (Local)', 'llama3.2', FALSE, TRUE)
ON CONFLICT (provider_name) DO NOTHING;

-- ── Auto-update updated_at trigger ────────────────────────────────────────
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ language 'plpgsql';

CREATE TRIGGER update_users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_sessions_updated_at
    BEFORE UPDATE ON chat_sessions
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_providers_updated_at
    BEFORE UPDATE ON llm_provider_configs
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();
