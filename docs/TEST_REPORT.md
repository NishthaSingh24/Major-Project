# Test Report (Phase 11)

- **Command**: `cd backend; .\mvnw.cmd test`
- **Database**: PostgreSQL 16.16 with `pgvector` (`pgvector/pgvector:pg16`, Flyway migrations `V1`–`V5`)
- **Result**: **BUILD SUCCESS** — **17 tests run, 0 failures, 0 errors, 0 skipped**

## Test Suites
| Test Class | Tests | Scope |
|---|---|---|
| `IncidentPlatformApplicationTests` | 1 | Context boot, `/actuator/health` `200`, unauthenticated `/api/*` `401` |
| `SchemaAndRepositoryTests` | 1 | Flyway `V1`–`V5`, Hibernate `validate`, `JSONB` & JPA persistence |
| `AuthAndRbacTests` | 3 | Registration (`EMPLOYEE` only, BCrypt), `401` bad credentials/missing token, 4-role matrix |
| `IncidentWorkflowTests` | 1 | Employee isolation (`403`), `MANAGEMENT` read-only, state machine, comments, audit log |
| `SlaAndNotificationTests` | 1 | P1 UTC deadlines, `AT_RISK` / `BREACHED`, idempotent escalation, notifications, `403` on dev SLA endpoint |
| `AiClassificationTests` | 2 | Mocked `ChatClient` valid JSON, accept/reject, malformed/invalid-enum/timeout fallbacks, `403` for `EMPLOYEE` |
| `SemanticSearchTests` | 1 | Mocked `EmbeddingModel` `pgvector` search, deduplication, `EMPLOYEE` privacy, dimension check, offline fallback |
| `RagAndKnowledgeTests` | 1 | Knowledge upload permissions, citations, feedback, insufficient context, LLM-down fallback, delete cascade |
| `ResolutionFeedbackLoopTests` | 1 | Approved-only `RESOLVED_INCIDENT` indexing, rejected exclusion, reopen history preservation |
| `UnitRulesTests` | 4 | Unit tests for `IncidentStateMachine`, `RuleBasedIncidentClassifier`, `TextChunker`, `VectorUtils` |
| `EndToEndWorkflowTests` | 1 | Full `create -> classify -> assign -> similar -> RAG -> resolve -> approve` flow |

## JaCoCo Coverage Summary (`target/site/jacoco/jacoco.csv`)
- **Total Line Coverage**: **80.8%** (`1476 / 1827` lines)
- **Total Instruction Coverage**: **78.1%** (`6792 / 8699` instructions)

| Package | Line Coverage |
|---|---|
| `com.kit.incident.security` | 94.6% (`88 / 93`) |
| `com.kit.incident.ai` | 84.6% (`427 / 505`) |
| `com.kit.incident.sla` | 83.8% (`114 / 136`) |
| `com.kit.incident.notification` | 82.9% (`34 / 41`) |
| `com.kit.incident.domain.entity` | 82.0% (`214 / 261`) |
| `com.kit.incident.knowledge` | 79.5% (`128 / 161`) |
| `com.kit.incident.auth` | 72.4% (`63 / 87`) |
| `com.kit.incident.incident` | 69.0% (`216 / 313`) |
| `com.kit.incident.common.error` | 50.0% (`16 / 32`) |
