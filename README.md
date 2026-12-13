# SQL Query Coach

**SQL Query Coach** is a full-stack Java + Spring Boot web application that helps students learn SQL by translating plain-English questions into PostgreSQL queries, explaining each clause step by step, and running queries safely against a sample company database (`departments`, `employees`, `projects`, `salaries`).

Students can also write and run their own `SELECT` queries, inspect the database schema, and use **Check my query** mode for AI-powered feedback on mistakes.

---

## Architecture Diagram

```mermaid
flowchart TD
    Browser["Student Browser (HTML, CSS, Vanilla JS)"] -->|"GET /api/schema"| SchemaCtrl["SchemaController"]
    Browser -->|"POST /api/query/run"| Interceptor["RateLimitInterceptor (ForwardedHeaderFilter IP)"]
    Browser -->|"POST /api/query/ask or /check"| Interceptor

    Interceptor -->|"Sliding-window check"| RateLimiter["RateLimiterService (Scheduled Cleanup)"]
    Interceptor --> QueryCtrl["QueryController"]

    QueryCtrl -->|"/ask or /check"| CoachSvc["QueryCoachService"]
    CoachSvc -->|"Metadata only (no rows)"| SchemaSvc["SchemaService"]
    CoachSvc -->|"Schema + question"| LlmClient["OpenAiCompatibleLlmClient (Timeouts)"]
    LlmClient -->|"HTTPS JSON"| ExternalLLM["OpenAI-Compatible Chat Completions API"]

    QueryCtrl -->|"/run"| ExecSvc["QueryExecutionService"]
    CoachSvc -->|"Untrusted LLM SQL"| ExecSvc

    ExecSvc --> Validator["SqlValidator (Single SELECT only)"]
    Validator --> Repo["QueryRepository (5s timeout, max 100 rows)"]
    Repo -->|"query_readonly role"| Postgres[("PostgreSQL 16")]
    SchemaSvc -->|"information_schema only"| Postgres
```

---

## Key Features

- **Natural-Language to SQL (`POST /api/query/ask`)**: Converts a plain-English question into a PostgreSQL `SELECT` query, returns a step-by-step explanation, executes it safely, and displays the results table.
- **Safe SQL Sandbox (`POST /api/query/run`)**: Lets students write and run their own `SELECT` queries with strict validation, timeouts, and row limits.
- **Check My Query (`POST /api/query/check`)**: Reviews a student's SQL query for syntax, join, or logic mistakes and optionally suggests a corrected `SELECT` query.
- **Schema Explorer (`GET /api/schema`)**: Displays tables, column types, nullability, and foreign keys in a collapsible UI panel.
- **XSS-Safe Frontend**: Built with plain HTML, CSS, and vanilla JavaScript using `document.createElement` and `textContent` only (never `innerHTML`).

---

## Security Design (Defense in Depth)

1. **LLM Output Treated as Untrusted**: Prompt instructions alone cannot stop prompt injection. Every SQL query returned by the LLM passes through the exact same `SqlValidator` and read-only execution path as student-written SQL.
2. **Strict `SqlValidator`**:
   - Allows only a single `SELECT` statement (strips at most one trailing `;` and rejects any other `;`).
   - Rejects SQL comments (`--`, `/*`, `*/`), dollar-quoted strings (`$$`), and unclosed string literals.
   - Masks single-quoted string literals before scanning for forbidden keywords (`INSERT`, `UPDATE`, `DELETE`, `DROP`, `ALTER`, `TRUNCATE`, `CREATE`, `INTO` for `SELECT ... INTO`, `GRANT`, `COPY`, etc.) and dangerous PostgreSQL functions (`pg_sleep*`, `pg_read_*`, `pg_ls_*`, `pg_terminate_backend`, `dblink*`, `lo_import`/`lo_export`, `set_config`).
3. **Separate Read-Only PostgreSQL Role**:
   - The primary admin role (`DB_USER`) runs idempotent `schema.sql` and `data.sql` at startup.
   - All student and LLM queries run through a separate `readOnlyJdbcTemplate` backed by `DB_READONLY_USER`, which has `SELECT`-only privileges (`NOSUPERUSER NOCREATEDB NOCREATEROLE`) and `HikariDataSource.setReadOnly(true)`.
4. **Query Timeout & Row Cap**:
   - `JdbcTemplate.setQueryTimeout(5)` prevents runaway queries or accidental cross joins from tying up database connections.
   - `JdbcTemplate.setMaxRows(101)` caps responses at 100 rows and sets `truncated: true` when more rows exist.
5. **No Row Data Sent to LLM**:
   - `SchemaService` reads only `information_schema.columns` and foreign-key constraints — actual table rows are never sent to external LLM APIs.
6. **Per-IP Rate Limiting with Trusted Proxy Support & Idle Cleanup**:
   - `server.forward-headers-strategy=framework` configures Spring's `ForwardedHeaderFilter` so `request.getRemoteAddr()` reflects the forwarded client IP without hand-parsing untrusted `X-Forwarded-For` headers in application code.
   - `RateLimiterService` enforces stricter limits on AI endpoints (`/ask`, `/check`: 10 req/60s) and more generous limits on `/run` (60 req/60s), with scheduled cleanup (`@Scheduled`) removing expired IP buckets so memory stays bounded.
7. **Secrets Never Hardcoded or Logged**:
   - `LLM_API_KEY` and database passwords are supplied via environment variables only, and `LlmProperties.toString()` redacts `apiKey`.

---

## Local Development Setup

### Prerequisites
- **Java 17**
- **Docker** (for PostgreSQL)
- An API key for an OpenAI-compatible Chat Completions provider (e.g., OpenAI, Groq, Gemini OpenAI endpoint, or local Ollama)

### Steps

1. **Copy the environment template and fill in your credentials**:
   ```powershell
   Copy-Item .env.example .env
   ```
   Edit `.env` to set `DB_PASSWORD`, `DB_READONLY_PASSWORD`, `LLM_BASE_URL`, `LLM_MODEL`, and `LLM_API_KEY`.

2. **Start PostgreSQL via Docker Compose**:
   ```powershell
   docker compose up -d
   ```
   Docker runs `docker/init-readonly.sh` on first startup to create the read-only role and configure default `SELECT` privileges.

3. **Run unit and controller tests** (no database or API key required):
   ```powershell
   .\mvnw.cmd test
   ```
   *(On macOS/Linux: `./mvnw test`)*

4. **Start the Spring Boot app**:
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```
   Spring Boot initializes `schema.sql` and `data.sql` automatically using the primary DB user.

5. **Open the app**:
   Visit [http://localhost:8080](http://localhost:8080) in your browser.

---

## Deployment Guide (Render or Railway)

Managed PostgreSQL services (Render, Railway, Neon, Supabase) do **not** run Docker's `/docker-entrypoint-initdb.d/` scripts (`docker/init-readonly.sh`). Follow these steps once per database:

1. **Provision a Managed PostgreSQL Database** on Render, Railway, Neon, or Supabase.
2. **Create the Read-Only Role Manually**:
   - Open [`docs/readonly-setup.sql`](docs/readonly-setup.sql), replace `query_coach`, `query_admin`, `query_readonly`, and `'REPLACE_WITH_STRONG_READONLY_PASSWORD'` with your database name, admin role, and desired read-only credentials.
   - Run the script once as your admin database user via `psql` or your provider's SQL console.
3. **Deploy the Web Service Using `Dockerfile`**:
   - Connect your GitHub repository to Render (Web Service -> Docker) or Railway (Deploy from Repo -> Dockerfile).
   - The multi-stage `Dockerfile` builds the JAR with Maven, runs as a non-root user (`appuser`) on `eclipse-temurin:17-jre-jammy`, and binds to `$PORT`.
4. **Configure Environment Variables** in Render/Railway (see table below). Use `DB_URL` (for example `jdbc:postgresql://<host>:5432/<db>?sslmode=require`).
5. **Configure Health Check Path**:
   - Set the platform health check path to `/actuator/health` (returns `{"status":"UP"}` when the app and database are healthy).

---

## Environment Variables

| Variable | Required | Default (Local) | Description |
| --- | --- | --- | --- |
| `PORT` / `SERVER_PORT` | No | `8080` | HTTP server port (`PORT` takes precedence for Render/Railway) |
| `DB_URL` | Cloud | *(built from `DB_HOST/PORT/NAME`)* | Full JDBC URL for primary datasource (e.g. `jdbc:postgresql://host:5432/db?sslmode=require`) |
| `DB_READONLY_URL` | No | `${DB_URL}` | Optional separate JDBC URL for read-only datasource |
| `DB_HOST` | Local | `localhost` | PostgreSQL host (used when `DB_URL` is unset) |
| `DB_PORT` | Local | `5432` | PostgreSQL port (used when `DB_URL` is unset) |
| `DB_NAME` | Local | `query_coach` | PostgreSQL database name (used when `DB_URL` is unset) |
| `DB_USER` | Yes | `query_admin` | Primary database user (owns schema and seeds `schema.sql`/`data.sql`) |
| `DB_PASSWORD` | Yes | *(none)* | Primary database user password |
| `DB_READONLY_USER` | Yes | `query_readonly` | Restricted read-only database user for running student/LLM queries |
| `DB_READONLY_PASSWORD` | Yes | *(none)* | Read-only database user password |
| `LLM_BASE_URL` | For `/ask` & `/check` | *(none)* | Base URL of OpenAI-compatible API (e.g. `https://api.openai.com/v1`) |
| `LLM_MODEL` | For `/ask` & `/check` | *(none)* | Model name (e.g. `gpt-4o-mini`) |
| `LLM_API_KEY` | For `/ask` & `/check` | *(none)* | Secret API key (never hardcoded or logged) |
| `RATE_LIMIT_AI_MAX_REQUESTS` | No | `10` | Max `/ask` and `/check` requests per IP per window |
| `RATE_LIMIT_RUN_MAX_REQUESTS` | No | `60` | Max `/run` requests per IP per window |
| `RATE_LIMIT_WINDOW_SECONDS` | No | `60` | Sliding rate-limit window duration in seconds |

---

## Screenshots

> Add screenshots of your running application here before sharing in your portfolio:

- **Main Workspace (Question -> Generated SQL -> Explanation -> Results Table)**: `docs/screenshots/ask-flow.png` *(placeholder)*
- **Database Schema Explorer & Check My Query Mode**: `docs/screenshots/check-mode.png` *(placeholder)*

---

## Limitations and Future Improvements

- **Regex/Token Validation vs. Full SQL AST Parser**: `SqlValidator` uses literal masking and regex rules, which are simple to audit and explain, but replacing it with a real SQL parser (such as JSqlParser or `libpg_query`) would eliminate edge-case ambiguity.
- **CTE Support (`WITH ... SELECT`)**: Currently only queries beginning with `SELECT` are permitted. Adding read-only CTE support via an AST parser would enable more advanced analytical SQL lessons while still blocking writable CTEs (`WITH d AS (DELETE ...) SELECT ...`).
- **Single-Instance In-Memory Rate Limiting**: `RateLimiterService` stores timestamps in a local `ConcurrentHashMap`. Scaling to multiple app instances would require a shared store such as Redis.
- **Per-User Authentication & History**: Adding user accounts would allow students to save favorite queries, track progress across practice prompts, and receive personalized rate quotas.
- **Trusted Proxy Pinning**: Behind custom load balancers, configure `server.tomcat.remoteip.internal-proxies` or a trusted proxy allowlist so only infrastructure-added `X-Forwarded-For` entries are honored.
