# IncidentIQ — AI-Powered Enterprise Incident Management & Intelligent Resolution Platform

B.Tech Major Project MVP built as a secure **modular monolith** using **Java 21**, **Spring Boot 3.4.5**, **PostgreSQL 16 + `pgvector`**, **Spring AI 1.0.0 + Ollama**, and **React + TypeScript + Vite**.

---

## Prerequisites & Exact Installation Commands

Install these tools **before** starting the project:

### Windows (PowerShell via `winget`)
```powershell
winget install Git.Git
winget install EclipseAdoptium.Temurin.21.JDK
winget install OpenJS.NodeJS.LTS
winget install Docker.DockerDesktop
winget install Ollama.Ollama
```

### macOS (Homebrew)
```bash
brew install git openjdk@21 node ollama
brew install --cask docker
```

### Verify Installed Versions (open a new terminal after installing)
```powershell
git --version
java -version          # Must be 21 LTS
node -v                # Must be 20+
npm -v
docker --version
docker compose version
ollama --version
```

### Pull Required Local AI Models (Ollama)
> Start the Ollama app/daemon first, then pull both lightweight models (~1.3 GB total):
```powershell
ollama pull qwen2.5:1.5b
ollama pull nomic-embed-text
ollama list
```
*(Optional: core ticketing, SLA, and notifications still work if Ollama is stopped via the rule-based fallback.)*

---

## Environment Setup
1. Copy `.env.example` to `.env`:
   ```powershell
   Copy-Item .env.example .env
   ```
2. Edit `.env` with your local database password, `JWT_SECRET` (32+ chars), and `DEV_SEED_PASSWORD` (dev profile only).
   - Never commit `.env` (already in `.gitignore`).
   - If port `5432` or `8080` is occupied on your host, set `POSTGRES_PORT=5433`, `DB_PORT=5433`, and `SERVER_PORT=8081` in `.env`.

---

## Running Locally (Development Mode)
1. **Start PostgreSQL + `pgvector`**:
   ```powershell
   docker compose up -d postgres
   docker compose ps
   ```
2. **Start Backend** (`dev` profile seeds demo users, teams, and 2 synthetic incidents):
   ```powershell
   cd backend
   .\mvnw.cmd spring-boot:run
   ```
3. **Start Frontend**:
   ```powershell
   cd frontend
   npm install
   npm run dev
   ```
4. Open `http://localhost:5173`.

---

## Running Full Stack via Docker Compose
> **Note**: In Docker Compose, `DOCKER_SPRING_PROFILE` defaults to `prod` (disables dev seeders and `/api/dev/**`). To enable demo seed accounts in Docker for a local viva demo, set `DOCKER_SPRING_PROFILE=dev` in `.env`.

```powershell
docker compose up -d --build
docker compose ps
```
- **Frontend**: `http://localhost:3000` (or `${FRONTEND_PORT}`)
- **Backend Health**: `http://localhost:8080/actuator/health` (or `${SERVER_PORT}`)
- **Ollama from Docker**: Uses `http://host.docker.internal:11434` (`extra_hosts: host-gateway` supports Windows, macOS, and Linux).
- **Stop containers** (preserves database volume `incident_pgdata`):
  ```powershell
  docker compose down
  ```
- **Reset database volume** (*destructive — deletes all local data*):
  ```powershell
  docker compose down -v
  ```

---

## Demo Accounts (`dev` profile only)
Password is read from `DEV_SEED_PASSWORD` in `.env` (change it before any shared demo):
- `employee@incident.local` (`EMPLOYEE`)
- `agent@incident.local` (`SUPPORT_AGENT`)
- `admin@incident.local` (`ADMIN`)
- `management@incident.local` (`MANAGEMENT`)

---

## Troubleshooting
- **Port 5432 already in use**: Set `POSTGRES_PORT=5433` and `DB_PORT=5433` in `.env`.
- **Port 8080 already in use**: Set `SERVER_PORT=8081` in `.env`.
- **Ollama offline**: Core incident creation, SLA, comments, and rule-based classification fallback continue working; `/api/ai/health` reports unavailable.

## Documentation Index
- [Architecture & Diagrams](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/docs/ARCHITECTURE.md)
- [REST API Reference](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/docs/API.md)
- [Demo Script (8–10 min)](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/docs/DEMO_SCRIPT.md)
- [Viva Q&A](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/docs/VIVA_QA.md)
- [Synopsis Traceability](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/docs/SYNOPSIS_TRACEABILITY.md)
- [Test Report](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/docs/TEST_REPORT.md)
- [Security Checklist](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/docs/SECURITY_CHECKLIST.md)
