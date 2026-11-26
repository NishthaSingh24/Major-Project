# Technical Decisions Log

## Phase 1 — Technology & Dependency Versions

| Component | Choice | Version / Image | Rationale |
|---|---|---|---|
| Language | Java | 21 LTS | Required fixed stack |
| Framework | Spring Boot | 3.4.5 | Stable Spring Boot 3.4.x release with Java 21 and Flyway 10 support |
| Build Tool | Maven + Maven Wrapper | 3.9.x (wrapper) | Reproducible builds without requiring global Maven install |
| Database | PostgreSQL + pgvector | `pgvector/pgvector:pg16` | PostgreSQL 16 with native vector similarity support |
| Migrations | Flyway | Managed by Spring Boot (`flyway-core` + `flyway-database-postgresql`) | Schema source of truth; Hibernate set to `validate` |
| Security | Spring Security | Managed by Spring Boot | Deny-by-default; `/actuator/health` permitted for health checks |
| Validation | Jakarta Bean Validation | `spring-boot-starter-validation` | Request DTO validation |
| Observability | Spring Boot Actuator | `spring-boot-starter-actuator` | Exposes `/actuator/health` |

## Configuration Decisions
- **JPA DDL Mode**: `validate` (Flyway owns all DDL, including `CREATE EXTENSION IF NOT EXISTS vector`).
- **Profiles**: `dev` active by default in local development via `SPRING_PROFILES_ACTIVE=dev`.
- **Secrets**: Environment variables only; `.env.example` provides safe local defaults.

## Phase 2 — Relational Schema & JPA Decisions

| Decision | Choice | Rationale |
|---|---|---|
| Primary Keys | `UUID` (`gen_random_uuid()` / `GenerationType.UUID`) | Safe, non-sequential IDs suitable for distributed/API exposure |
| Timestamps | `TIMESTAMPTZ` mapped to `java.time.Instant` | Consistent UTC storage across application and database |
| Enums | `VARCHAR` + SQL `CHECK` constraints + `@Enumerated(EnumType.STRING)` | Readable in SQL and safe against enum ordinal reordering |
| AI Structured Output | PostgreSQL `JSONB` via Hibernate `@JdbcTypeCode(SqlTypes.JSON)` | Flexible storage for `ai_suggestions.payload`, `audit_logs.details`, and `knowledge_chunks.metadata` |
| Vector Column | Unconstrained `vector` in `knowledge_chunks.embedding` | Avoids guessing embedding dimensions before the Ollama model is confirmed in Phase 7; exact dimension `(N)` and vector index will be locked in Phase 7 |
| Assignment Model | Current assignment on `incidents` + history in `incident_assignments` | Fast current-queue queries plus full assignment audit trail |


## Phase 3 — Authentication & RBAC Decisions

| Decision | Choice | Rationale |
|---|---|---|
| JWT Library | `io.jsonwebtoken:jjwt` `0.12.6` (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`) | Maintained, clean HMAC-SHA256 signing/parsing API for Java 21 |
| Password Hashing | `BCryptPasswordEncoder` | Industry-standard salted adaptive hashing |
| Session Policy | `SessionCreationPolicy.STATELESS` | Stateless JWT bearer authentication via `JwtAuthenticationFilter` |
| 401 vs 403 Handling | Custom `RestAuthenticationEntryPoint` (`401`) & `RestAccessDeniedHandler` (`403`) | Ensures consistent JSON error responses (`ApiErrorResponse`) |
| Public Registration | `/api/auth/register` creates `Role.EMPLOYEE` only | Prevents privilege escalation; `ADMIN` / `SUPPORT_AGENT` / `MANAGEMENT` are provisioned via dev seeder or admin action |
| Dev Seed Accounts | `DevUserSeeder` (`@Profile("dev")`, `app.dev-seed.enabled=true`) | Reads `DEV_SEED_PASSWORD` from `.env`; disabled outside `dev` profile |


## Phase 6 — AI Classification Decisions

| Decision | Choice | Rationale |
|---|---|---|
| Spring AI | `1.0.0` (`spring-ai-bom` + `spring-ai-starter-model-ollama`) | Official GA release compatible with Spring Boot `3.4.5` |
| Chat Model | `qwen2.5:1.5b` (via `OLLAMA_CHAT_MODEL`) | Lightweight (~1 GB) for 8 GB RAM laptops with good JSON adherence |
| Async Execution | `@Async` + `@TransactionalEventListener(AFTER_COMMIT)` | Employee receives incident immediately; AI runs after DB commit |
| Prompt Injection Defense | `<untrusted_incident_data>` delimiter + strict system prompt + enum validation | Rejects invented enums or malformed JSON and falls back safely |
| Fallback | `RuleBasedIncidentClassifier` | Guarantees incident workflow continues if Ollama is down or slow |


## Phase 7 — Embeddings & Semantic Search Decisions

| Decision | Choice | Rationale |
|---|---|---|
| Embedding Model | `nomic-embed-text` (Ollama) | Verified 768-dim output via `/api/embeddings`; lightweight (~274 MB) |
| Vector Dimension | `vector(768)` in `V4__incident_embeddings_and_vector_dim.sql` | Locked to exact verified model dimension; runtime check rejects mismatches |
| Index Type | HNSW (`vector_cosine_ops`) | Fast cosine similarity search (`1 - (embedding <=> query)`) |
| Deduplication | SHA-256 `content_hash` on incident text | Avoids redundant Ollama embedding calls when text is unchanged |
| Privacy | SQL-level role predicates on `reporter_id` / `assigned_agent_id` / `assigned_team_id` | Prevents cross-user data leakage through similarity results |


## Phase 8 — Knowledge Ingestion & RAG Decisions

| Decision | Choice | Rationale |
|---|---|---|
| PDF Extraction | Apache PDFBox `3.0.3` | Lightweight PDF text extraction without Tika's heavy transitive footprint |
| Chunking | Word-bounded `TextChunker` (~450 words, 60-word overlap) | ~550–700 tokens per chunk, preserving context across boundaries |
| Grounding & Safety | `<untrusted_retrieved_context>` + `<untrusted_incident_data>` + `min-similarity: 0.45` | Short-circuits to `insufficientContext=true` if no chunk meets threshold; preserves citations if LLM is down |
