# Viva Q&A (25 Questions Answered from the Actual Codebase)

1. **Why did you choose a modular monolith over microservices?**
   A modular monolith (`auth`, `security`, `incident`, `sla`, `notification`, `ai`, `knowledge`) gives clean package boundaries and ACID transactions between incidents, SLAs, audit logs, and `pgvector` embeddings without distributed network overhead.
2. **How do you prevent Hibernate from accidentally altering production schemas?**
   `spring.jpa.hibernate.ddl-auto` is set to `validate`, and Flyway (`V1`–`V5`) is the sole owner of schema DDL.
3. **Why use `pgvector` inside PostgreSQL instead of Pinecone or Milvus?**
   `pgvector` keeps relational incident metadata and 768-dim vectors in one transactional database, enabling SQL `JOIN`s for role-based privacy filtering during similarity search.
4. **How do you ensure an Employee cannot register themselves as an Admin?**
   `RegisterRequest` has no `role` field, and `AuthService.registerEmployee()` hardcodes `Role.EMPLOYEE`.
5. **What is the difference between `401` and `403` in your API?**
   `RestAuthenticationEntryPoint` returns `401 Unauthorized` when the JWT is missing/invalid; `RestAccessDeniedHandler` returns `403 Forbidden` when the user is authenticated but lacks the required role or ownership.
6. **How is password security implemented?**
   Passwords are salted and hashed with `BCryptPasswordEncoder` (`$2a$10$`) and never returned in `UserSummaryDto`.
7. **How do you prevent IDOR (Insecure Direct Object Reference) on incidents?**
   `IncidentService.requireCanView()` checks `reporter.id` for `EMPLOYEE` and `assignedAgent`/`assignedTeam` for `SUPPORT_AGENT`, throwing `403` otherwise.
8. **How do you prevent IDOR in semantic similarity search?**
   `IncidentEmbeddingService.appendRoleVisibilityFilter()` injects `reporter_id = ?` or `(assigned_agent_id = ? OR assigned_team_id = ?)` directly into the `pgvector` SQL query.
9. **How does the incident state machine prevent invalid transitions?**
   `IncidentStateMachine` defines an explicit `Map<IncidentStatus, Set<IncidentStatus>>` and throws `400 Bad Request` on disallowed transitions like `NEW -> CLOSED`.
10. **How are SLA deadlines calculated and stored?**
    `SlaService` looks up `SlaPolicy` by priority (`P1`–`P4`), adds `responseMinutes` and `resolutionMinutes` to UTC `createdAt`, and persists `responseDueAt` and `resolutionDueAt` as `TIMESTAMPTZ`.
11. **How do you make SLA escalation idempotent?**
    `IncidentSlaRecord` has a boolean `escalated` flag; `SlaService.evaluateOpenSlasAt()` only escalates and notifies when `!record.isEscalated()`.
12. **Why inject a `java.time.Clock` bean?**
    Using `Clock.systemUTC()` ensures UTC consistency and lets `DevSlaController` and tests simulate time offsets deterministically.
13. **What happens if Ollama is down when an employee creates an incident?**
    Classification runs asynchronously (`@Async` + `@TransactionalEventListener(AFTER_COMMIT)`), so incident creation succeeds immediately; `AiClassificationService` catches the error and stores a `RuleBasedIncidentClassifier` suggestion marked `FALLBACK`.
14. **How do you defend against prompt injection?**
    Incident fields and retrieved chunks are wrapped in `<untrusted_incident_data>` and `<untrusted_retrieved_context>` tags, system prompts instruct the model to treat them strictly as data, and `parseAndValidate()` rejects invented enum values.
15. **Why `qwen2.5:1.5b` and `nomic-embed-text`?**
    They fit comfortably on an 8 GB RAM CPU laptop (~1 GB + ~274 MB) while supporting JSON mode and 768-dim embeddings.
16. **How did you determine the `vector(768)` column dimension?**
    By calling Ollama's `/api/embeddings` endpoint on `nomic-embed-text` (`DIMENSION: 768`), then locking `vector(768)` in `V4` and validating `vector.length == 768` in `VectorUtils`.
17. **How do you avoid redundant embedding calls?**
    `IncidentEmbeddingService` stores a SHA-256 `content_hash` of the incident text and skips `EmbeddingModel.embed()` if the hash and model name match.
18. **How are uploaded knowledge documents chunked?**
    `DocumentTextExtractor` extracts text from `.md`, `.txt`, and `.pdf` (Apache PDFBox `3.0.3`, max 5 MB), and `TextChunker` splits into ~450-word chunks with 60-word overlap.
19. **What happens if no knowledge document matches the incident?**
    If no `INDEXED` chunk meets `min-similarity` (`0.45`), `RagResolutionService` short-circuits and returns `insufficientContext = true` without letting the LLM hallucinate.
20. **What happens in RAG if the chat model fails?**
    `RagResolutionService` catches the LLM error and still returns the retrieved `RagCitationDto` list with `aiAvailable = false`.
21. **How do you prevent unverified resolutions from polluting RAG?**
    Only `ADMIN`-approved resolutions (`POST /api/incidents/{id}/resolution-review` with `approved=true`) are indexed as `RESOLVED_INCIDENT` in `knowledge_sources`.
22. **What happens when a resolved incident is reopened?**
    `RESOLVED -> IN_PROGRESS` clears `closedAt` while preserving all prior `ai_suggestions`, `comments`, and `audit_logs`.
23. **Why aren't frontend route guards enough for security?**
    `RequireRole` in React only improves UX; any direct `curl` request is still checked by Spring Security filters and `@PreAuthorize` / service-layer checks.
24. **How does the frontend talk to the backend in dev vs Docker?**
    In dev, Vite proxies `/api` to `http://localhost:8081`; in Docker, Nginx serves the built SPA and proxies `/api` to `http://backend:8080`.
25. **How are dev seeders disabled in production?**
    `DevUserSeeder`, `DevIncidentSeeder`, and `DevSlaController` are annotated with `@Profile("dev")`, and Docker Compose defaults `DOCKER_SPRING_PROFILE=prod`.
