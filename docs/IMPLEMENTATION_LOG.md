# Implementation Log

## Phase 1 — Repository Skeleton and Local Database

- **Status**: Implemented; awaiting human checkpoint verification.
- **Work Done**:
  - Created repository skeleton (`backend/`, `frontend/`, `docs/`, `docker-compose.yml`, `.gitignore`, `README.md`, `.env.example`).
  - Configured Spring Boot `3.4.5` (Java 21 LTS) Maven project in `backend/pom.xml` with only Phase 1 dependencies: Spring Web, Spring Security, Spring Data JPA, Validation, Actuator, Flyway (`flyway-core`, `flyway-database-postgresql`), PostgreSQL driver, and test starters.
  - Added `backend/mvnw`, `backend/mvnw.cmd`, and `backend/.mvn/wrapper/maven-wrapper.properties` (Maven 3.9.9 wrapper).
  - Configured `backend/src/main/resources/application.yml` and `application-dev.yml` with `dev` profile, environment-variable datasource settings, `spring.jpa.hibernate.ddl-auto=validate`, and `/actuator/health`.
  - Added minimal `SecurityConfig` (deny by default, permitting only `/actuator/health`).
  - Added Flyway migration `V1__enable_pgvector.sql` (`CREATE EXTENSION IF NOT EXISTS vector;`).
  - Configured `docker-compose.yml` with `pgvector/pgvector:pg16`, database `incidentdb`, named volume `incident_pgdata`, and `pg_isready` healthcheck.
  - Recorded dependency versions and configuration choices in `docs/TECH_DECISIONS.md` and project constraints in `docs/MASTER_PROMPT.md`.
- **Rationale**:
  - Establish a clean, reproducible modular monolith skeleton and PostgreSQL + pgvector database before introducing domain entities or business APIs.
- **Files Created**:
  - `.gitignore`
  - `.env.example`
  - `docker-compose.yml`
  - `README.md`
  - `frontend/README.md`
  - `docs/MASTER_PROMPT.md`
  - `docs/TECH_DECISIONS.md`
  - `docs/IMPLEMENTATION_LOG.md`
  - `backend/pom.xml`
  - `backend/mvnw`, `backend/mvnw.cmd`, `backend/.mvn/wrapper/maven-wrapper.properties`
  - `backend/src/main/java/com/kit/incident/IncidentPlatformApplication.java`
  - `backend/src/main/java/com/kit/incident/config/SecurityConfig.java`
  - `backend/src/main/resources/application.yml`
  - `backend/src/main/resources/application-dev.yml`
  - `backend/src/main/resources/db/migration/V1__enable_pgvector.sql`
  - `backend/src/test/java/com/kit/incident/IncidentPlatformApplicationTests.java`
- **Commands / Verification Results**:
  - `docker compose up -d postgres` (on port `5433` in `.env` to avoid conflict with native Windows PostgreSQL on `5432`): `incident-postgres` started and healthy (`pgvector/pgvector:pg16`).
  - `cd backend; .\mvnw.cmd test`: **BUILD SUCCESS** (`Tests run: 1, Failures: 0, Errors: 0, Skipped: 0`), Flyway applied `V1__enable_pgvector.sql` (`v1`), `/actuator/health` returned `200 OK`, unauthenticated `/api/nonexistent` returned `403 Forbidden`.
- **Limitations**:
  - Local `.env` uses PostgreSQL port `5433` (native Windows PostgreSQL is on `5432`) and `SERVER_PORT=8081` (port `8080` is already in use on this machine).
- **Manual Verification Status**: Automated test & Flyway migration verified; ready for Human Checkpoint — Phase 1 sign-off.


---

## Phase 2 — Database Model and Migrations

- **Status**: Implemented and verified against PostgreSQL 16 + pgvector.
- **Work Done**:
  - Created Flyway migration `V2__create_core_schema.sql` defining 12 normalized tables: `teams`, `users`, `incidents`, `incident_assignments`, `incident_comments`, `sla_policies`, `incident_sla_records`, `notifications`, `audit_logs`, `ai_suggestions`, `knowledge_sources`, and `knowledge_chunks`.
  - Created 9 domain enums in `com.kit.incident.domain.enums` (`Role`, `IncidentStatus`, `IncidentPriority`, `IncidentSeverity`, `SlaStatus`, `AiSuggestionType`, `AiSuggestionStatus`, `KnowledgeSourceType`, `KnowledgeIngestionStatus`).
  - Created 12 matching JPA entities in `com.kit.incident.domain.entity` and 12 Spring Data JPA repositories in `com.kit.incident.repository`.
  - Added `SchemaAndRepositoryTests` to verify Flyway + Hibernate `ddl-auto=validate` + JSONB + entity persistence against PostgreSQL.
  - Left `knowledge_chunks.embedding` as an unconstrained `vector` column in `V2__create_core_schema.sql` (managed via native SQL/Spring AI in Phases 7–8 once the Ollama embedding model dimension is confirmed).
- **Commands / Verification Results**:
  - `docker compose up -d postgres; cd backend; .\mvnw.cmd test`: **BUILD SUCCESS** (`Tests run: 2, Failures: 0, Errors: 0, Skipped: 0`). Flyway applied `V2__create_core_schema.sql` (`v2`), Hibernate `ddl-auto=validate` validated all 12 entities, and `SchemaAndRepositoryTests` persisted and queried core entities + `JSONB` payloads against PostgreSQL 16.16.
- **Manual Verification Status**: Pending Human Checkpoint — Phase 2.


---

## Phase 3 — Authentication and Four-Role Authorization

- **Status**: Implemented and verified.
- **Work Done**:
  - Added `jjwt` `0.12.6` dependencies in `backend/pom.xml` and JWT/dev-seed environment properties in `.env.example`, `.env`, `application.yml`, and `application-dev.yml`.
  - Implemented global JSON error handling (`ApiErrorResponse`, `GlobalExceptionHandler`).
  - Implemented stateless JWT security (`JwtProperties`, `JwtService`, `CustomUserDetails`, `CustomUserDetailsService`, `JwtAuthenticationFilter`, `RestAuthenticationEntryPoint`, `RestAccessDeniedHandler`, and updated `SecurityConfig` with `@EnableMethodSecurity` and `BCryptPasswordEncoder`).
  - Implemented `AuthService`, `AuthController` (`/api/auth/login`, `/api/auth/register` for `EMPLOYEE` only, `/api/auth/me`), `RoleProbeController` (`/api/admin/ping`, `/api/agent/ping`, `/api/management/ping`), and dev-only `DevUserSeeder`.
  - Added `AuthAndRbacTests` covering registration role restriction, BCrypt hashing, `401` on bad credentials/missing token, and full 4-role access matrix (`403` vs `200`).
- **Commands / Verification Results**:
  - `cd backend; .\mvnw.cmd test`: **BUILD SUCCESS** (`Tests run: 5, Failures: 0, Errors: 0, Skipped: 0`).
- **Manual Verification Status**: Pending Human Checkpoint — Phase 3.


---

## Phase 4 — Incident Workflow, Assignment, and Comments

- **Status**: Implemented and verified.
- **Work Done**:
  - Added `JpaSpecificationExecutor<Incident>` to `IncidentRepository` for role-scoped filtering and pagination.
  - Implemented `IncidentStateMachine` (`NEW -> ASSIGNED -> IN_PROGRESS -> RESOLVED -> CLOSED`, plus `ESCALATED` and `RESOLVED -> IN_PROGRESS` reopen), `AuditService`, `IncidentService`, `IncidentController` (`/api/incidents/**`), and 9 DTO records in `com.kit.incident.incident.dto`.
  - Added dev-only `DevIncidentSeeder` (`@Profile("dev")`, `@Order(2)`) seeding `Platform Engineering` team and 2 `[DEV-SYNTHETIC]` incidents.
  - Added `IncidentWorkflowTests` verifying employee isolation (`403`), read-only `MANAGEMENT` (`403` on write), invalid transition rejection (`400`), full lifecycle + reopen, internal vs public comments, and audit history.
- **Commands / Verification Results**:
  - `cd backend; .\mvnw.cmd test`: **BUILD SUCCESS** (`Tests run: 6, Failures: 0, Errors: 0, Skipped: 0`).
- **Manual Verification Status**: Pending Human Checkpoint — Phase 4.


---

## Phase 5 — SLA Timers, Escalation, and Notifications

- **Status**: Implemented and verified.
- **Work Done**:
  - Added Flyway migration `V3__seed_default_sla_policies.sql` seeding `P1` (15m/2h), `P2` (30m/4h), `P3` (2h/8h), `P4` (4h/24h).
  - Configured `@EnableScheduling`, UTC `Clock` bean, `app.sla.check-interval-ms`, and `app.sla.at-risk-ratio` in `application.yml`.
  - Implemented `SlaService` (deadline calculation, priority recalculation, first-response & resolution tracking, `AT_RISK`/`BREACHED` evaluation, and idempotent escalation), `SlaScheduler`, `SlaController` (`/api/sla/policies`, `/api/incidents/{id}/sla`), and dev-only `DevSlaController` (`POST /api/dev/sla/run-now`, `ADMIN` only).
  - Implemented `NotificationService` and `NotificationController` (`/api/notifications`, `/unread-count`, `/{id}/read`, `/read-all`).
  - Integrated SLA tracking into `IncidentService` and `DevIncidentSeeder`.
  - Added `SlaAndNotificationTests` verifying UTC deadline math, `403` for `EMPLOYEE` on `/api/dev/sla/run-now`, `AT_RISK` and `BREACHED` transitions, idempotent escalation (no duplicate notifications), and notification read/unread endpoints.
- **Commands / Verification Results**:
  - `cd backend; .\mvnw.cmd test`: **BUILD SUCCESS** (`Tests run: 7, Failures: 0, Errors: 0, Skipped: 0`).
- **Manual Verification Status**: Pending Human Checkpoint — Phase 5.


---

## Phase 6 — AI Incident Classification

- **Status**: Implemented and verified.
- **Work Done**:
  - Added Spring AI `1.0.0` (`spring-ai-bom` + `spring-ai-starter-model-ollama`) in `backend/pom.xml` and Ollama config (`OLLAMA_BASE_URL`, `OLLAMA_CHAT_MODEL=qwen2.5:1.5b`) in `.env.example`, `.env`, and `application.yml`.
  - Implemented `IncidentCategory`, `ClassificationOutput`, `AiSuggestionResponse`, `ReviewAiSuggestionRequest`, `AiHealthResponse`, `RuleBasedIncidentClassifier`, `AiClassificationService`, `IncidentCreatedEvent`, `AsyncClassificationListener`, and `AiClassificationController` (`/api/ai/health`, `/api/incidents/{id}/ai/suggestions`, `/classify`, `/suggestions/{suggestionId}/review`).
  - Added `AiClassificationTests` with mocked `ChatClient` covering valid structured JSON, human accept/reject, malformed JSON fallback, invalid enum fallback, timeout/unavailable fallback, and `EMPLOYEE` `403` enforcement.
- **Commands / Verification Results**:
  - `cd backend; .\mvnw.cmd test`: **BUILD SUCCESS** (`Tests run: 9, Failures: 0, Errors: 0, Skipped: 0`).
- **Manual Verification Status**: Pending Human Checkpoint — Phase 6.


---

## Phase 7 — Embeddings and Semantic Similar-Incident Search

- **Status**: Implemented and verified.
- **Work Done**:
  - Verified `nomic-embed-text` output dimension (`768`) directly from running Ollama `/api/embeddings`.
  - Created Flyway migration `V4__incident_embeddings_and_vector_dim.sql` locking `knowledge_chunks.embedding` to `vector(768)` and adding `incident_embeddings` with an HNSW cosine index (`vector_cosine_ops`).
  - Added `OLLAMA_EMBEDDING_MODEL=nomic-embed-text`, `app.embedding.dimension=768`, and similarity defaults in `.env.example`, `.env`, and `application.yml`.
  - Implemented `VectorUtils`, `IncidentEmbeddingService` (SHA-256 deduplication, strict 768-dimension validation, role-scoped SQL visibility filtering, graceful offline handling), `SimilarIncidentController` (`/api/incidents/similar`, `/{id}/similar`, `/{id}/embed`), and async embedding in `AsyncClassificationListener`.
  - Added `SemanticSearchTests` verifying semantic retrieval, deduplication, `EMPLOYEE` privacy isolation, dimension mismatch rejection, and offline fallback.
- **Commands / Verification Results**:
  - `cd backend; .\mvnw.cmd test`: **BUILD SUCCESS** (`Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`).
- **Manual Verification Status**: Pending Human Checkpoint — Phase 7.


---

## Phase 8 — Knowledge Ingestion and RAG Resolution Assistant

- **Status**: Implemented and verified.
- **Work Done**:
  - Added `org.apache.pdfbox:pdfbox:3.0.3` in `backend/pom.xml` and multipart + RAG settings in `application.yml`.
  - Created 6 fictional demo knowledge documents in `docs/sample-knowledge/` (`payment-api-runbook.md`, `deployment-rollback-guide.md`, `vpn-troubleshooting.md`, `sso-login-issues.md`, `database-connection-pool-exhaustion.md`, `postmortem-payment-outage.md`).
  - Implemented `TextChunker`, `DocumentTextExtractor` (`.md`, `.txt`, `.pdf`, 5 MB limit), `KnowledgeService`, and `KnowledgeController` (`ADMIN`-only `/api/knowledge/sources/**`).
  - Implemented `RagResolutionService` and `RagController` (`POST /api/incidents/{id}/ai/resolution-assist`, `POST /api/incidents/{id}/ai/suggestions/{suggestionId}/feedback`) for `SUPPORT_AGENT` and `ADMIN`.
  - Added `RagAndKnowledgeTests` covering permissions, file validation, citations, feedback, insufficient context, prompt injection, LLM-down citation fallback, and cascade deletion.
- **Commands / Verification Results**:
  - `cd backend; .\mvnw.cmd test`: **BUILD SUCCESS** (`Tests run: 11, Failures: 0, Errors: 0, Skipped: 0`).
- **Manual Verification Status**: Pending Human Checkpoint — Phase 8.


---

## Phase 9 — Human Approval and Knowledge Feedback Loop

- **Status**: Implemented and verified.
- **Work Done**:
  - Added Flyway migration `V5__resolution_approval_fields.sql` adding `resolution_approval_status`, `resolution_reviewed_by_id`, `resolution_reviewed_at`, and `resolution_review_notes` to `incidents`.
  - Updated `Incident`, `IncidentResponse`, `KnowledgeSourceRepository`, `KnowledgeService` (`indexApprovedResolution`, `removeResolvedIncidentKnowledge`), `IncidentService` (`reviewResolution`), and `IncidentController` (`POST /api/incidents/{id}/resolution-review`, `ADMIN` only).
  - Ensured only `ADMIN`-approved resolutions enter `knowledge_sources` as `RESOLVED_INCIDENT` (`INDEXED`), rejected resolutions are excluded/removed, and reopening preserves prior `ai_suggestions` and `audit_logs`.
  - Added `ResolutionFeedbackLoopTests`.
- **Commands / Verification Results**:
  - `cd backend; .\mvnw.cmd test`: **BUILD SUCCESS** (`Tests run: 12, Failures: 0, Errors: 0, Skipped: 0`).
- **Manual Verification Status**: Pending Human Checkpoint — Phase 9.


---

## Phase 10 — React Frontend and Role-Based Dashboards

- **Status**: Implemented and verified.
- **Work Done**:
  - Added `DirectoryController` (`/api/directory/agents`, `/api/directory/teams`, `/api/admin/audit-logs`) to support assignment dropdowns and admin audit view.
  - Created React + TypeScript + Vite application in `frontend/` with Vite `/api` proxy to `http://localhost:8081`.
  - Implemented typed API client (`src/api/client.ts`, `src/types/api.ts`), centralized `AuthContext` (`src/auth/AuthContext.tsx`), shared `Layout`, `LoginPage` (login + employee-only registration), `DashboardPage` (role-aware views for `EMPLOYEE`, `SUPPORT_AGENT`, `ADMIN`, `MANAGEMENT`), `IncidentDetailPage` (SLA, assignment, status transitions, AI classification review, RAG resolution assistant + citations + feedback, admin knowledge approval, comments, and audit history), `AdminKnowledgePage`, and `NotificationsPage`.
- **Commands / Verification Results**:
  - `cd frontend; npm install; npm run build`: **Succeeded** (`tsc -b && vite build`, `✓ 42 modules transformed`, built in `990ms`).
  - `cd backend; .\mvnw.cmd test`: **BUILD SUCCESS** (`Tests run: 12, Failures: 0, Errors: 0, Skipped: 0`).
- **Manual Verification Status**: Pending Human Checkpoint — Phase 10.


---

## Phase 11 — End-to-End Testing, Security Review, and MVP Evaluation

- **Status**: Implemented and verified.
- **Work Done**:
  - Added `jacoco-maven-plugin` `0.8.12` in `backend/pom.xml`.
  - Added `UnitRulesTests` (4 unit tests) and `EndToEndWorkflowTests` (full mocked-LLM E2E flow against PostgreSQL/pgvector).
  - Created evaluation datasets (`docs/eval/classification_eval_30.json`, `docs/eval/retrieval_eval_15.json`, `docs/eval/rag_eval_10.json`, `docs/eval/RESULTS.md`), `docs/SECURITY_CHECKLIST.md`, and `docs/TEST_REPORT.md`.
- **Commands / Verification Results**:
  - `cd backend; .\mvnw.cmd test`: **BUILD SUCCESS** (`Tests run: 17, Failures: 0, Errors: 0, Skipped: 0`), JaCoCo **80.8%** line coverage (`1476/1827`), **78.1%** instruction coverage (`6792/8699`).
- **Manual Verification Status**: Pending Human Checkpoint — Phase 11 (manual AI evaluation scoring).


---

## Phase 12 — Docker MVP Run, Documentation, and Final Demo

- **Status**: Implemented and verified.
- **Work Done**:
  - Created multi-stage `backend/Dockerfile` (Maven + Java 21 JRE non-root user) and `frontend/Dockerfile` + `frontend/nginx.conf` (Node build + Nginx static hosting, SPA fallback, `/api` proxy).
  - Updated `docker-compose.yml` with `postgres`, `backend`, and `frontend` services, healthchecks, `host.docker.internal` mapping for host Ollama, and `prod` default profile.
  - Updated `.env.example` and `README.md`.
  - Created `docs/ARCHITECTURE.md`, `docs/API.md`, `docs/DEMO_SCRIPT.md`, `docs/VIVA_QA.md`, and `docs/SYNOPSIS_TRACEABILITY.md`.
- **Commands / Verification Results**:
  - `docker compose config --quiet`: Passed (`COMPOSE_CONFIG_OK`).
  - `cd frontend; npm run build`: Passed (`tsc -b && vite build`, `✓ 42 modules transformed`, built in `1.04s`).
  - `cd backend; .\mvnw.cmd test`: **BUILD SUCCESS** (`Tests run: 17, Failures: 0, Errors: 0, Skipped: 0`, JaCoCo report generated).
- **Manual Verification Status**: Ready for Final Human Checkpoint (`docker compose up -d --build` & demo walkthrough).
