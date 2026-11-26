# Live Demo Script (8–10 Minutes)

1. **Login as Employee**: Open the UI, sign in as `employee@incident.local`.
2. **Create Incident**: Submit *"Payment API HTTP 500 after deployment"* (`payment-api`, `P1`). Show immediate creation and SLA deadlines.
3. **AI Classification & Agent Acceptance**: Sign in as `agent@incident.local`, open the incident, view the `ai_suggestions` classification (`qwen2.5:1.5b`), and click **Accept**.
4. **Semantic Similar-Incident Search**: On the Agent dashboard, search `"checkout fails with internal server error after release"` and show it retrieves `INC-DEMO-001` with cosine similarity score.
5. **Knowledge Upload & RAG Citations**: Sign in as `admin@incident.local`, upload `docs/sample-knowledge/payment-api-runbook.md`, wait for `INDEXED`, then as Agent click **Get AI Assistance** and inspect the grounded steps and citations.
6. **Resolve & Admin Approval**: As Agent, transition to `IN_PROGRESS` then `RESOLVED` with resolution notes. As Admin, click **Approve for Knowledge Base**.
7. **Knowledge Reuse**: Create a new semantically similar payment incident and show the approved resolution (`RESOLVED_INCIDENT`) appears in RAG citations.
8. **SLA Escalation**: On `AdminKnowledgePage`, click **Run SLA Check (Dev)** (or call `/api/dev/sla/run-now?offsetMinutes=130`) to demonstrate idempotent breach escalation and notifications.
9. **Graceful Fallback**: Stop Ollama, create a new incident, and show ticket creation succeeds with `rule-based-fallback` and RAG returns retrieved citations with an AI-unavailable notice.
