# System Architecture

## 1. Component Architecture
```mermaid
flowchart LR
    UI["React + TypeScript + Vite<br/>(Nginx in Docker)"] -->|/api/*| API["Spring Boot Modular Monolith<br/>(Java 21, Spring Security JWT)"]
    API --> Auth["Auth & RBAC<br/>(auth, security)"]
    API --> Core["Incident & SLA Core<br/>(incident, sla, notification)"]
    API --> AI["AI & Knowledge<br/>(ai, knowledge)"]
    Core --> DB[("PostgreSQL 16 + pgvector<br/>Flyway V1-V5")]
    AI --> DB
    AI -->|Spring AI 1.0.0| Ollama["Ollama Local Models<br/>qwen2.5:1.5b + nomic-embed-text"]
```

## 2. Incident State Machine
```mermaid
stateDiagram-v2
    [*] --> NEW
    NEW --> ASSIGNED: Assign agent/team
    ASSIGNED --> IN_PROGRESS: Start work
    ASSIGNED --> ESCALATED: SLA breach
    IN_PROGRESS --> ESCALATED: Escalate / SLA breach
    ESCALATED --> IN_PROGRESS: Resume work
    IN_PROGRESS --> RESOLVED: Record resolution notes
    ESCALATED --> RESOLVED: Record resolution notes
    RESOLVED --> IN_PROGRESS: Reopen (preserves history)
    RESOLVED --> CLOSED: Close ticket
    CLOSED --> [*]
```

## 3. RAG & Human-in-the-Loop Sequence
```mermaid
sequenceDiagram
    participant Agent as Support Agent
    participant API as RagResolutionService
    participant DB as PostgreSQL + pgvector
    participant LLM as Ollama (qwen2.5:1.5b)
    participant Admin as Admin Reviewer

    Agent->>API: POST /api/incidents/{id}/ai/resolution-assist
    API->>DB: Cosine similarity search on INDEXED knowledge_chunks
    DB-->>API: Top-K chunks + source metadata
    API->>LLM: Prompt with <untrusted_incident_data> + <untrusted_retrieved_context>
    LLM-->>API: Structured JSON (SUGGESTED causes, steps, insufficientContext)
    API-->>Agent: ResolutionAssistResponse + Citations
    Agent->>API: POST /api/incidents/{id}/status (RESOLVED + notes)
    Admin->>API: POST /api/incidents/{id}/resolution-review (approved=true)
    API->>DB: Index as RESOLVED_INCIDENT in knowledge_sources/chunks
```

## 4. Database ER Diagram
```mermaid
erDiagram
    teams ||--o{ users : "members"
    teams ||--o{ incidents : "assigned_team"
    users ||--o{ incidents : "reporter / assigned_agent"
    incidents ||--o{ incident_assignments : "history"
    incidents ||--o{ incident_comments : "comments"
    incidents ||--|| incident_sla_records : "sla"
    sla_policies ||--o{ incident_sla_records : "policy"
    incidents ||--o{ ai_suggestions : "suggestions"
    incidents ||--o| incident_embeddings : "vector(768)"
    knowledge_sources ||--o{ knowledge_chunks : "chunks + vector(768)"
    incidents ||--o{ knowledge_sources : "approved_resolution"
    users ||--o{ notifications : "recipient"
    users ||--o{ audit_logs : "actor"
```
