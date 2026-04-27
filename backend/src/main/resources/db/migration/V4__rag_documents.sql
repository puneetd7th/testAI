-- V4__rag_documents.sql
-- Table to track uploaded documents for RAG management

CREATE TABLE IF NOT EXISTS rag_documents (
    id          UUID PRIMARY KEY, -- Matches the doc_id used in vector store
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    file_name   VARCHAR(255) NOT NULL,
    file_type   VARCHAR(100),
    file_size   BIGINT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_rag_docs_user_id ON rag_documents(user_id);
