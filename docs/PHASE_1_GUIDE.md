# Phase 1 Learning Guide — High-Level to Low-Level

This guide explains **what** we built in Phase 1, **why** each piece exists, and **how** it works under the hood—moving from the big picture down to individual files and configuration lines.

---

## 1. High-Level Picture: What Problem Does Phase 1 Solve?

Before writing business features (users, incidents, SLAs, AI, or React UI), an enterprise backend needs a **reliable, reproducible foundation**:

1. **A modular monolith project layout** (`backend/`, `frontend/`, `docs/`) so everything lives in one clean repository.
2. **A local PostgreSQL database with `pgvector`**, running in Docker so any teammate or evaluator can start the exact same database with one command.
3. **Schema-first migrations (Flyway)** instead of letting Hibernate auto-generate tables, so database changes are versioned and repeatable.
4. **Secure-by-default Spring Boot skeleton** with an `/actuator/health` endpoint that proves the app starts, connects to PostgreSQL, and runs Flyway migrations.
5. **Zero-secret configuration** using `.env` + `.env.example`, keeping credentials out of Git.

---

## 2. Mid-Level Architecture: How the Pieces Connect

```text
Browser / Test (http://localhost:8081/actuator/health)
        │
        ▼
Spring Boot App (Java 21, port 8081)
  ├── SecurityConfig        ──► Allows /actuator/health; blocks everything else
  ├── application.yml       ──► Loads ../.env, configures HikariCP & Flyway
  └── Flyway                ──► Runs V1__enable_pgvector.sql on startup
        │
        ▼  (JDBC: jdbc:postgresql://localhost:5433/incidentdb)
Docker Container: incident-postgres (pgvector/pgvector:pg16)
  ├── Port mapping: 5433 (host) ──► 5432 (container)
  └── Named volume: incident_pgdata (persists DB data across restarts)
```

### Why These Design Choices?
- **Why Docker for PostgreSQL?** Installing PostgreSQL + compiling the `pgvector` C extension natively on Windows is error-prone. The `pgvector/pgvector:pg16` image ships PostgreSQL 16 with `pgvector` pre-installed.
- **Why port `5433` in `.env`?** Your machine already had a native Windows `postgres` service listening on port `5432`. Mapping Docker's PostgreSQL to host port `5433` avoids collisions without touching your existing Windows installation.
- **Why `ddl-auto: validate` + Flyway?** In production-grade apps, `hibernate.ddl-auto=update` is dangerous because it can silently alter or break schemas. With `validate`, Hibernate only checks that Java entities match the database, while **Flyway** owns all schema changes via SQL files (`V1__...`, `V2__...`).

---

## 3. Low-Level Walkthrough: File by File

### A. Environment & Infrastructure (Root)

1. **[.env.example](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/.env.example)** and **`.env`**
   - `.env.example` is committed to Git as a template with placeholder values.
   - `.env` holds your actual local values (`POSTGRES_PASSWORD`, `DB_PASSWORD`, `POSTGRES_PORT=5433`, `DB_PORT=5433`, `SERVER_PORT=8081`) and is **ignored by Git**.
2. **[.gitignore](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/.gitignore)**
   - Prevents `.env`, `backend/target/`, `node_modules/`, IDE files, and build artifacts from being committed.
3. **[docker-compose.yml](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/docker-compose.yml)**
   - Defines one service: `postgres` using `pgvector/pgvector:pg16`.
   - Reads `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, and `POSTGRES_PORT` from `.env`.
   - Attaches a named volume `incident_pgdata` so your database survives `docker compose down`.
   - Includes a `healthcheck` (`pg_isready`) so you can verify the DB is actually accepting connections, not just started.

---

### B. Backend Build & Wrapper (`backend/`)

4. **[backend/pom.xml](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/backend/pom.xml)**
   - Uses `spring-boot-starter-parent` **3.4.5** and **Java 21**.
   - Includes only Phase 1 dependencies:
     - `spring-boot-starter-web`: Embedded Tomcat + REST controllers.
     - `spring-boot-starter-security`: Authentication & authorization filter chain.
     - `spring-boot-starter-data-jpa`: Hibernate / JPA repository support.
     - `spring-boot-starter-validation`: Bean Validation (`@NotNull`, `@NotBlank`, etc. for future DTOs).
     - `spring-boot-starter-actuator`: Production health/metrics endpoints (`/actuator/health`).
     - `flyway-core` + `flyway-database-postgresql`: Runs versioned SQL migrations on PostgreSQL.
     - `postgresql`: JDBC driver (`runtime` scope).
     - `spring-boot-starter-test` + `spring-security-test`: JUnit 5, MockMvc, and security test helpers.
   - Intentionally excludes Spring AI, Kafka, and Redis for Phase 1.

5. **[backend/mvnw.cmd](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/backend/mvnw.cmd)**, **[backend/.mvn/wrapper/mvnw.ps1](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/backend/.mvn/wrapper/mvnw.ps1)**, and **[backend/.mvn/wrapper/maven-wrapper.properties](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/backend/.mvn/wrapper/maven-wrapper.properties)**
   - A Maven Wrapper automatically downloads and uses **Maven 3.9.9** (`~/.m2/wrapper/dists`) so you don't need Maven installed globally on PATH.
   - On Windows, `mvnw.cmd` delegates to `mvnw.ps1` via PowerShell.

---

### C. Spring Boot Application & Configuration

6. **[IncidentPlatformApplication.java](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/backend/src/main/java/com/kit/incident/IncidentPlatformApplication.java)**
   - The `@SpringBootApplication` entry point in package `com.kit.incident`.

7. **[SecurityConfig.java](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/backend/src/main/java/com/kit/incident/config/SecurityConfig.java)**
   - Configures Spring Security's `SecurityFilterChain`:
     - `SessionCreationPolicy.STATELESS`: Prepares for stateless JWT authentication in Phase 3 (no server-side HTTP sessions).
     - `.requestMatchers("/actuator/health").permitAll()`: Lets health checks work without login.
     - `.anyRequest().authenticated()`: **Deny-by-default**—every other endpoint is locked down.

8. **[application.yml](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/backend/src/main/resources/application.yml)** & **[application-dev.yml](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/backend/src/main/resources/application-dev.yml)**
   - `spring.config.import`: Automatically loads `.env` (or `../.env` when running inside `backend/`) so Spring Boot picks up `DB_PORT`, `DB_PASSWORD`, `SERVER_PORT`, etc.
   - `spring.datasource.*`: Connects HikariCP to `jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${DB_NAME:incidentdb}`.
   - `spring.jpa.hibernate.ddl-auto: validate` and `open-in-view: false` (best practice so DB connections aren't held open during view rendering).
   - `management.endpoints.web.exposure.include: health` (and `show-details: always` in `dev` profile) so `/actuator/health` reports PostgreSQL status.

9. **[V1__enable_pgvector.sql](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/backend/src/main/resources/db/migration/V1__enable_pgvector.sql)**
   - Contains `CREATE EXTENSION IF NOT EXISTS vector;`.
   - Flyway tracks this in `public.flyway_schema_history` as version `1` (`1 - enable pgvector`).

---

### D. Automated Verification

10. **[IncidentPlatformApplicationTests.java](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/backend/src/test/java/com/kit/incident/IncidentPlatformApplicationTests.java)**
    - Boots the full Spring context against PostgreSQL (`@SpringBootTest` + `@ActiveProfiles("dev")`) and uses `MockMvc` to verify:
      - `GET /actuator/health` returns `200 OK`.
      - `GET /api/nonexistent` (unauthenticated) returns `403 Forbidden` (confirming deny-by-default security works).

---

## 4. What Happens When You Run the App (Step-by-Step)

1. `docker compose up -d postgres` starts `incident-postgres` with `pgvector/pgvector:pg16` on `localhost:5433`.
2. `.\mvnw.cmd spring-boot:run` starts Spring Boot:
   - Reads `application.yml` → imports `../.env` → applies `application-dev.yml`.
   - Opens a HikariCP connection pool to `localhost:5433/incidentdb`.
   - Flyway checks `flyway_schema_history` and runs `V1__enable_pgvector.sql` if not already applied.
   - Hibernate starts with `ddl-auto=validate`.
   - Tomcat binds port `8081`.
   - `GET http://localhost:8081/actuator/health` queries PostgreSQL (`isValid()`) and returns `{"status":"UP", ...}`.

---

## 5. Key Viva / Interview Takeaways from Phase 1

- **"Why use Flyway instead of `ddl-auto=update`?"** — Flyway makes schema changes explicit, version-controlled, and repeatable across environments; `validate` catches entity-vs-schema mismatches at startup.
- **"Why is `/actuator/health` permitted while everything else is blocked?"** — Container orchestrators and developers need a health probe without credentials, while all business routes must be **deny-by-default**.
- **"Why `pgvector` in PostgreSQL instead of a separate vector DB?"** — Keeps the MVP a simple modular monolith with transactional consistency between relational incident data and vector embeddings.

---

## 6. Post-Phase 1 Updates (Phases 2–3)

- **Schema & Entities (Phase 2)**: Added `V2__create_core_schema.sql` with 12 tables, 9 enums, 12 JPA entities, and 12 Spring Data repositories.
- **Security & Auth (Phase 3)**:
  - `SecurityConfig` now uses `JwtAuthenticationFilter`, `BCryptPasswordEncoder`, `@EnableMethodSecurity`, and returns `401 Unauthorized` (instead of `403`) when unauthenticated requests hit protected endpoints.
  - `.env` now also includes `JWT_SECRET`, `JWT_EXPIRATION_MS`, and `DEV_SEED_PASSWORD` for dev-only seeded accounts (`DevUserSeeder`).
