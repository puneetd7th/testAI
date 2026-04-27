-- V3__reset_vector_store.sql
-- Drop the existing vector store table to allow it to be recreated with the correct dimensions (4096)
DROP TABLE IF EXISTS vector_store;
