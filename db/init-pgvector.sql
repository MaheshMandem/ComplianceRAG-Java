CREATE EXTENSION IF NOT EXISTS vector;

-- Reference pgvector index migration for high-scale vector similarity search
-- Application JPA tables work seamlessly on both H2 and PostgreSQL;
-- when running on pgvector, an HNSW index can be attached on native vector columns.
CREATE TABLE IF NOT EXISTS pgvector_audit_info (
    id SERIAL PRIMARY KEY,
    note TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT NOW()
);

INSERT INTO pgvector_audit_info (note)
VALUES ('pgvector extension enabled for Enterprise AI Knowledge Assistant');
