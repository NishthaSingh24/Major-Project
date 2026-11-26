-- Phase 2: Core MVP Relational Schema
-- Uses UUID primary keys, TIMESTAMPTZ (UTC), CHECK constraints for enums,
-- JSONB for structured AI output, and unconstrained pgvector column (dimension locked in Phase 7).

CREATE TABLE teams (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name        VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(500),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE users (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email         VARCHAR(255) NOT NULL UNIQUE,
    full_name     VARCHAR(150) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role          VARCHAR(30)  NOT NULL CHECK (role IN ('EMPLOYEE', 'SUPPORT_AGENT', 'ADMIN', 'MANAGEMENT')),
    team_id       UUID REFERENCES teams(id) ON DELETE SET NULL,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_users_role ON users(role);
CREATE INDEX idx_users_team_id ON users(team_id);

CREATE TABLE incidents (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reference_code     VARCHAR(32)  NOT NULL UNIQUE,
    title              VARCHAR(255) NOT NULL,
    description        TEXT         NOT NULL,
    affected_service   VARCHAR(150),
    category           VARCHAR(100),
    impact_details     TEXT,
    status             VARCHAR(30)  NOT NULL CHECK (status IN ('NEW', 'ASSIGNED', 'IN_PROGRESS', 'ESCALATED', 'RESOLVED', 'CLOSED')),
    priority           VARCHAR(10)  NOT NULL CHECK (priority IN ('P1', 'P2', 'P3', 'P4')),
    severity           VARCHAR(20)  NOT NULL CHECK (severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    reporter_id        UUID         NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    assigned_agent_id  UUID         REFERENCES users(id) ON DELETE SET NULL,
    assigned_team_id   UUID         REFERENCES teams(id) ON DELETE SET NULL,
    resolution_notes   TEXT,
    resolved_at        TIMESTAMPTZ,
    closed_at          TIMESTAMPTZ,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_incidents_status ON incidents(status);
CREATE INDEX idx_incidents_priority ON incidents(priority);
CREATE INDEX idx_incidents_reporter_id ON incidents(reporter_id);
CREATE INDEX idx_incidents_assigned_agent_id ON incidents(assigned_agent_id);
CREATE INDEX idx_incidents_assigned_team_id ON incidents(assigned_team_id);
CREATE INDEX idx_incidents_created_at ON incidents(created_at DESC);

CREATE TABLE incident_assignments (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    incident_id      UUID        NOT NULL REFERENCES incidents(id) ON DELETE CASCADE,
    assigned_agent_id UUID       REFERENCES users(id) ON DELETE SET NULL,
    assigned_team_id  UUID       REFERENCES teams(id) ON DELETE SET NULL,
    assigned_by_id   UUID        NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    reason           VARCHAR(500),
    assigned_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_incident_assignments_incident_id ON incident_assignments(incident_id);

CREATE TABLE incident_comments (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    incident_id UUID        NOT NULL REFERENCES incidents(id) ON DELETE CASCADE,
    author_id   UUID        NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    body        TEXT        NOT NULL,
    internal    BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_incident_comments_incident_id ON incident_comments(incident_id);

CREATE TABLE sla_policies (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    priority           VARCHAR(10) NOT NULL UNIQUE CHECK (priority IN ('P1', 'P2', 'P3', 'P4')),
    response_minutes   INTEGER     NOT NULL CHECK (response_minutes > 0),
    resolution_minutes INTEGER     NOT NULL CHECK (resolution_minutes > 0),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE incident_sla_records (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    incident_id       UUID        NOT NULL UNIQUE REFERENCES incidents(id) ON DELETE CASCADE,
    sla_policy_id     UUID        NOT NULL REFERENCES sla_policies(id) ON DELETE RESTRICT,
    response_due_at   TIMESTAMPTZ NOT NULL,
    resolution_due_at TIMESTAMPTZ NOT NULL,
    first_responded_at TIMESTAMPTZ,
    resolved_at       TIMESTAMPTZ,
    status            VARCHAR(20) NOT NULL CHECK (status IN ('ON_TRACK', 'AT_RISK', 'BREACHED', 'MET')),
    escalated         BOOLEAN     NOT NULL DEFAULT FALSE,
    escalated_at      TIMESTAMPTZ,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_incident_sla_status ON incident_sla_records(status);
CREATE INDEX idx_incident_sla_resolution_due ON incident_sla_records(resolution_due_at);

CREATE TABLE notifications (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    recipient_id UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    incident_id  UUID         REFERENCES incidents(id) ON DELETE CASCADE,
    title        VARCHAR(200) NOT NULL,
    message      TEXT         NOT NULL,
    is_read      BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_notifications_recipient_read ON notifications(recipient_id, is_read);

CREATE TABLE audit_logs (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id    UUID         REFERENCES users(id) ON DELETE SET NULL,
    entity_type VARCHAR(60)  NOT NULL,
    entity_id   UUID         NOT NULL,
    action      VARCHAR(80)  NOT NULL,
    details     JSONB,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_logs_entity ON audit_logs(entity_type, entity_id);
CREATE INDEX idx_audit_logs_created_at ON audit_logs(created_at DESC);

CREATE TABLE ai_suggestions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    incident_id     UUID        NOT NULL REFERENCES incidents(id) ON DELETE CASCADE,
    suggestion_type VARCHAR(40) NOT NULL CHECK (suggestion_type IN ('CLASSIFICATION', 'RESOLUTION_ASSIST')),
    model_name      VARCHAR(120) NOT NULL,
    payload         JSONB       NOT NULL,
    status          VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'FALLBACK')),
    latency_ms      INTEGER,
    reviewed_by_id  UUID        REFERENCES users(id) ON DELETE SET NULL,
    reviewed_at     TIMESTAMPTZ,
    helpful         BOOLEAN,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_ai_suggestions_incident_id ON ai_suggestions(incident_id);

CREATE TABLE knowledge_sources (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title            VARCHAR(255) NOT NULL,
    source_type      VARCHAR(30)  NOT NULL CHECK (source_type IN ('MARKDOWN', 'TEXT', 'PDF', 'RESOLVED_INCIDENT')),
    file_name        VARCHAR(255),
    ingestion_status VARCHAR(20)  NOT NULL CHECK (ingestion_status IN ('PENDING', 'INDEXED', 'FAILED')),
    error_message    TEXT,
    uploaded_by_id   UUID         REFERENCES users(id) ON DELETE SET NULL,
    incident_id      UUID         REFERENCES incidents(id) ON DELETE SET NULL,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_knowledge_sources_status ON knowledge_sources(ingestion_status);

CREATE TABLE knowledge_chunks (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_id    UUID        NOT NULL REFERENCES knowledge_sources(id) ON DELETE CASCADE,
    chunk_index  INTEGER     NOT NULL,
    content      TEXT        NOT NULL,
    metadata     JSONB,
    -- Unconstrained pgvector column; exact dimension (e.g. 768) will be locked in Phase 7 after verifying the Ollama embedding model.
    embedding    vector,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (source_id, chunk_index)
);

CREATE INDEX idx_knowledge_chunks_source_id ON knowledge_chunks(source_id);
