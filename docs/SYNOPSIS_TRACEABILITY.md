# Synopsis Traceability Matrix

| MVP Objective | Implementation | Verification |
|---|---|---|
| Four-role authentication & RBAC | `SecurityConfig`, `JwtService`, `AuthController`, `DirectoryController` | `AuthAndRbacTests` (3 tests) |
| Incident CRUD, assignment, comments, state machine | `IncidentService`, `IncidentController`, `IncidentStateMachine`, `AuditService` | `IncidentWorkflowTests` (1 test) |
| SLA deadlines, at-risk/breach, idempotent escalation & notifications | `SlaService`, `SlaScheduler`, `NotificationService`, `V3` seed | `SlaAndNotificationTests` (1 test) |
| AI classification + rule-based fallback | `AiClassificationService`, `RuleBasedIncidentClassifier`, `AsyncClassificationListener` | `AiClassificationTests` (2 tests) + live Ollama check |
| `pgvector` embeddings & privacy-filtered semantic search | `IncidentEmbeddingService`, `SimilarIncidentController`, `V4` HNSW index | `SemanticSearchTests` (1 test) + live Ollama check |
| Knowledge ingestion (`.md`/`.txt`/`.pdf`) & grounded RAG | `KnowledgeService`, `DocumentTextExtractor`, `TextChunker`, `RagResolutionService` | `RagAndKnowledgeTests` (1 test) + live Ollama check |
| Human approval loop for `RESOLVED_INCIDENT` knowledge | `IncidentService.reviewResolution`, `KnowledgeService.indexApprovedResolution`, `V5` | `ResolutionFeedbackLoopTests` (1 test) |
| React + TypeScript + Vite role-based UI | `frontend/src/pages/*`, `AuthContext`, `api/client.ts` | `npm run build` (`tsc -b && vite build`) |
| Automated testing, JaCoCo & security review | `UnitRulesTests`, `EndToEndWorkflowTests`, JaCoCo `0.8.12`, `SECURITY_CHECKLIST.md` | 17/17 tests passing, 80.8% line coverage |
| Containerized MVP & docs | `backend/Dockerfile`, `frontend/Dockerfile`, `docker-compose.yml`, `docs/*` | `docker compose config` |
