# IncidentIQ — Complete Beginner-Friendly Project Guide

> **What is this document?**
> This guide explains the entire **AI-Powered Enterprise Incident Management & Intelligent Resolution Platform (IncidentIQ)** in simple, everyday language—what each part does, which technologies were used, *why* they were chosen, and *how* everything works together from start to finish.

---

## 1. The Big Picture: What Does This Project Do?

Imagine you work at a company and suddenly the **Payment API** starts crashing with an `HTTP 500` error, or your **Corporate VPN** keeps disconnecting.

Normally, you raise an IT support ticket, wait for someone to read it, figure out how urgent it is, search old tickets or PDFs to find a fix, and manually track deadlines.

**IncidentIQ automates the busywork while keeping humans in control:**
1. An **Employee** reports an IT problem.
2. The system **immediately** saves the ticket, calculates **SLA deadlines** (how fast support must reply and fix it), and runs **AI in the background** to suggest the category, priority, and team.
3. A **Support Agent** opens the ticket, reviews the AI's suggestion (accepts or rejects it), searches for **similar past incidents by meaning**, and asks the **RAG Assistant** for step-by-step troubleshooting grounded in company runbooks—with **exact citations**.
4. Once the agent fixes the issue, an **Admin** reviews the resolution. Only **human-approved** resolutions are added to the trusted knowledge base for future incidents.
5. If **Ollama (the local AI)** is turned off or slow, **nothing breaks**—a rule-based fallback takes over and core ticketing keeps working 100%.

---

## 2. The Four User Roles (Who Can Do What?)

Security is enforced on the **backend server** (Spring Security), not just by hiding buttons in the browser.

| Role | Who they are | What they can do | What they CANNOT do |
|---|---|---|---|
| **EMPLOYEE** | Regular staff | Create incidents, view **only their own** incidents, add public comments | Cannot view other employees' tickets, change priority/status, or access AI/Admin tools |
| **SUPPORT_AGENT** | IT engineers | View incidents assigned to them or their team, update status, add internal notes, run AI classification & RAG assistant | Cannot upload/delete company knowledge docs or approve resolutions for the knowledge base |
| **ADMIN** | Platform admins | View/manage all incidents, assign agents/teams, upload/delete knowledge docs, view audit logs, approve/reject resolutions for knowledge reuse | — |
| **MANAGEMENT** | Leadership | Read-only operational overview (counts, SLA status, policy targets) | Cannot create, edit, assign, comment, or trigger AI/admin actions |

---

## 3. Tech Stack: What We Used & Why

| Layer | Technology | Version | Why we chose it (Beginner Explanation) |
|---|---|---|---|
| **Backend Language** | Java | 21 LTS | Fast, strongly typed, industry standard for enterprise backends, Long-Term Support. |
| **Backend Framework** | Spring Boot | 3.4.5 | Bundles web server (Tomcat), security, database access, and validation into one clean **modular monolith**. |
| **Security** | Spring Security + JJWT + BCrypt | JJWT 0.12.6 | **BCrypt** scrambles passwords so even database admins can't read them. **JWT** gives each logged-in user a signed digital pass. |
| **Database** | PostgreSQL + `pgvector` | Postgres 16 | Stores normal tables (users, tickets) **and** 768-number AI vectors in **one** database, so we can filter by user permissions and similarity together. |
| **Schema Migrations** | Flyway | Managed by Boot | Tracks database table changes in numbered SQL files (`V1` through `V5`) so the database is identical on every machine. |
| **AI Framework** | Spring AI | 1.0.0 | Official Spring library to talk to local Ollama models using clean Java interfaces (`ChatClient`, `EmbeddingModel`). |
| **Local AI Models** | Ollama (`qwen2.5:1.5b` + `nomic-embed-text`) | Local CPU | Runs 100% offline on your laptop (no paid API keys, no data sent to the cloud). Lightweight enough for 8 GB RAM. |
| **PDF Reader** | Apache PDFBox | 3.0.3 | Extracts plain text from uploaded `.pdf` runbooks without heavy dependencies. |
| **Frontend** | React + TypeScript + Vite | React 18 | Builds a fast, responsive web UI with TypeScript catching typos/API mismatches before the code even runs. |
| **Containers** | Docker Compose + Nginx | Postgres, Backend, Frontend | Packages database, backend, and frontend so the entire app starts with one command (`docker compose up -d --build`). |

---

## 4. Which Part Does What? (Project Structure)

### Root Folder
- `docker-compose.yml` — Starts the 3 containers: `postgres`, `backend`, and `frontend`.
- `.env` / `.env.example` — Holds passwords, ports (`5433`, `8082`, `3000`), JWT secret, and Ollama model names. `.env` is ignored by Git so secrets are never leaked.

### Backend (`backend/src/main/java/com/kit/incident/`)
Our backend is a **Modular Monolith**—one application divided into clean, single-purpose folders:

1. **`domain/entity/` & `domain/enums/` & `repository/`**
   - Java classes representing the 13 database tables (`User`, `Incident`, `IncidentSlaRecord`, `KnowledgeSource`, etc.) and Spring Data JPA interfaces that read/write them.
2. **`security/` & `config/SecurityConfig.java`**
   - `JwtService`: Creates and verifies JWT login tokens.
   - `JwtAuthenticationFilter`: Checks the `Authorization: Bearer ...` header on every API request.
   - `RestAuthenticationEntryPoint` & `RestAccessDeniedHandler`: Return clean JSON `401` (not logged in) and `403` (not allowed) errors.
3. **`auth/`**
   - `AuthController` & `AuthService`: Handles `/api/auth/login`, `/api/auth/register` (always creates `EMPLOYEE` only), and `/api/auth/me`.
   - `DirectoryController`: Lists agents, teams, and admin audit logs.
   - `DevUserSeeder`: In `dev` mode only, creates the 4 demo accounts using `DEV_SEED_PASSWORD` from `.env`.
4. **`incident/`**
   - `IncidentController` & `IncidentService`: Creates, lists (paginated + filtered by role), updates, assigns, comments, and fetches audit history.
   - `IncidentStateMachine`: Enforces valid status transitions (`NEW -> ASSIGNED -> IN_PROGRESS -> RESOLVED -> CLOSED`, plus `ESCALATED` and reopen `RESOLVED -> IN_PROGRESS`). Blocks invalid jumps like `NEW -> CLOSED`.
   - `AuditService`: Writes a permanent log entry in `audit_logs` for every important action.
5. **`sla/` & `notification/`**
   - `SlaService` & `SlaScheduler`: Calculates UTC response/resolution deadlines (`P1`: 15m/2h, `P2`: 30m/4h, `P3`: 2h/8h, `P4`: 4h/24h). Every minute, checks for `AT_RISK` or `BREACHED` tickets and escalates **idempotently** (never sends duplicate escalations).
   - `NotificationService` & `NotificationController`: Stores in-app alerts and tracks read/unread counts.
6. **`ai/`**
   - `AiClassificationService`: Sends incident text (wrapped in `<untrusted_incident_data>` tags to block prompt injection) to `qwen2.5:1.5b` and validates the JSON response.
   - `RuleBasedIncidentClassifier`: Backup keyword classifier if Ollama is down or returns invalid JSON/enums.
   - `AsyncClassificationListener`: Runs classification & embedding **in the background** after an incident is saved so the employee doesn't wait.
   - `IncidentEmbeddingService` & `SimilarIncidentController`: Converts incident text into 768-number vectors using `nomic-embed-text`, saves them in `pgvector`, and finds similar incidents while respecting user privacy.
   - `RagResolutionService` & `RagController`: Finds top matching knowledge chunks, sends them inside `<untrusted_retrieved_context>` to `qwen2.5:1.5b`, and returns **SUGGESTED** causes, steps, risk notes, and **citations** (or admits `insufficientContext: true` when no matching document exists).
7. **`knowledge/`**
   - `DocumentTextExtractor` & `TextChunker`: Reads `.md`, `.txt`, and `.pdf` files (max 5 MB) and splits them into ~450-word chunks with 60-word overlap.
   - `KnowledgeService` & `KnowledgeController`: Embeds chunks into `pgvector`, tracks `PENDING` / `INDEXED` / `FAILED` status, and indexes `ADMIN`-approved incident resolutions.

### Frontend (`frontend/src/`)
- `api/client.ts` & `types/api.ts`: Sends `fetch` requests with the saved JWT token and handles errors cleanly.
- `auth/AuthContext.tsx`: Remembers who is logged in across page refreshes.
- `pages/LoginPage.tsx`: Sign-in and employee registration (with quick-fill demo email buttons).
- `pages/DashboardPage.tsx`: Adapts to your role (KPI cards, report form for Employees, semantic search & queue for Agents/Admins, read-only overview for Management).
- `pages/IncidentDetailPage.tsx`: Full ticket workspace—SLA timers, assignment, status transitions, AI classification review, similar incidents, RAG assistant + citations, admin knowledge approval, comments, and audit history.
- `pages/AdminKnowledgePage.tsx`: Upload/delete runbooks, view SLA policies, run dev SLA check, and inspect system audit logs.
- `pages/NotificationsPage.tsx`: View and mark notifications as read.

---

## 5. How It Works Step-by-Step (Key Flows)

### Flow A: Creating a Ticket & Background AI
1. Employee submits a ticket (`POST /api/incidents`).
2. `IncidentService` saves the ticket (`NEW`), `SlaService` calculates UTC deadlines, and `AuditService` logs `INCIDENT_CREATED` + `SLA_CREATED`.
3. **Immediately**, the employee sees their new ticket (`201 Created`).
4. In the background (`@Async`), `AsyncClassificationListener` asks Ollama `qwen2.5:1.5b` to classify it (saving a `PENDING` suggestion) and asks `nomic-embed-text` to save its 768-dim vector in `incident_embeddings`.

### Flow B: Semantic Search ("Search by Meaning")
- Normal keyword search fails if a user types *"checkout fails with internal server error"* when the ticket says *"Payment API returning 500"*.
- `nomic-embed-text` turns both sentences into 768 numbers pointing in a similar direction in vector space.
- PostgreSQL `pgvector` computes cosine similarity (`1 - (embedding <=> query)`) and returns the match—while filtering out any ticket the logged-in user isn't allowed to see.

### Flow C: RAG Resolution Assistant & Safety
1. Agent clicks **Get AI Assistance** (`POST /api/incidents/{id}/ai/resolution-assist`).
2. `RagResolutionService` embeds the ticket, finds the top 5 `INDEXED` chunks with similarity `>= 0.45`, and sends **only those chunks** + the ticket to `qwen2.5:1.5b`.
3. If no chunk meets `0.45`, the system immediately returns `insufficientContext: true` (preventing AI hallucinations).
4. If Ollama is offline, it still returns the retrieved **citations** with `aiAvailable: false`.

### Flow D: Human-Approved Knowledge Loop
1. Agent marks an incident `RESOLVED` with resolution notes.
2. Only an **ADMIN** can click **Approve for Knowledge Base** (`POST /api/incidents/{id}/resolution-review`).
3. Approved resolutions are chunked, embedded, and stored as `RESOLVED_INCIDENT` in `knowledge_sources`, making them searchable for future incidents. Rejected ones are excluded.

---

## 6. Database Tables Explained Simply (13 Tables)

1. `teams` — Support teams (e.g., *Platform Engineering*).
2. `users` — Accounts with `email`, BCrypt `password_hash`, `role`, and optional `team_id`.
3. `incidents` — Tickets (`reference_code`, `title`, `description`, `status`, `priority`, `severity`, `resolution_notes`, `resolution_approval_status`).
4. `incident_assignments` — History of who each ticket was assigned to and when.
5. `incident_comments` — Public replies and agent-only `internal` notes.
6. `sla_policies` — Response & resolution minute targets for `P1`–`P4`.
7. `incident_sla_records` — Exact UTC `response_due_at`, `resolution_due_at`, `status`, and `escalated` flag per ticket.
8. `notifications` — In-app alerts for SLA warnings, breaches, and escalations.
9. `audit_logs` — Permanent timeline of who did what (with `JSONB` details).
10. `ai_suggestions` — Stores AI classification & RAG outputs (`JSONB`), model name, latency, and human accept/reject/helpful feedback.
11. `knowledge_sources` — Metadata for uploaded `.md`/`.txt`/`.pdf` runbooks and approved `RESOLVED_INCIDENT` entries.
12. `knowledge_chunks` — Text chunks + `vector(768)` embeddings for RAG retrieval.
13. `incident_embeddings` — `vector(768)` embeddings + SHA-256 `content_hash` for fast similar-incident search.

---

## 7. Quick Reference: Running & Testing

- **Docker Full Stack** (`http://localhost:3000`):
  ```powershell
  docker compose up -d --build
  docker compose ps
  ```
- **Run Backend Automated Tests + JaCoCo Coverage**:
  ```powershell
  cd backend
  .\mvnw.cmd test
  ```
- **Demo Accounts** (`DEV_SEED_PASSWORD` in `.env`):
  `employee@incident.local`, `agent@incident.local`, `admin@incident.local`, `management@incident.local`.
