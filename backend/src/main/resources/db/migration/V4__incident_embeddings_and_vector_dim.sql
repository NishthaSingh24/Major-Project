-- Phase 7: Lock pgvector dimension to 768 (verified against Ollama nomic-embed-text)
-- and add incident_embeddings table for semantic similar-incident search.

ALTER TABLE knowledge_chunks
    ALTER COLUMN embedding TYPE vector(768);

CREATE TABLE incident_embeddings (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    incident_id  UUID         NOT NULL UNIQUE REFERENCES incidents(id) ON DELETE CASCADE,
    model_name   VARCHAR(120) NOT NULL,
    content_hash VARCHAR(64)  NOT NULL,
    embedding    vector(768)  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_incident_embeddings_hnsw
    ON incident_embeddings USING hnsw (embedding vector_cosine_ops);
