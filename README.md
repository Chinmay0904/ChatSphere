# ChatSphere

ChatSphere is a portfolio-grade, real-time messaging application built in phases. The repository
now contains **Phases 1–9**: the foundation, session authentication and profiles, direct
conversations, realtime delivery (STOMP), group conversations with membership history and admin
controls, notifications through a transactional outbox and Kafka, and the advanced messaging
features — attachments, edits, soft deletes, in-conversation search, reactions, replies, blocking
and reporting.

## What is included

- **Frontend** (`frontend/`): React 19 + TypeScript + Vite + Tailwind 4
  - Landing page, real login/register, authenticated messaging workspace, settings, 404 page
  - Conversation list with unread badges and last-message previews
  - New-chat dialog with debounced user search and idempotent direct-thread creation
  - Cursor-paginated message history, day separators, optimistic send/retry outbox
  - STOMP realtime messages, typing indicators, presence and per-message delivery/read status
  - Group creation with user search and multi-select, group info/edit panel, admin/member roles,
    member add/remove/promote, leave group, and per-recipient group receipts
  - File, image and voice-note attachments with authorized downloads, inline image previews and
    audio playback
  - Message actions: reactions, threaded quotes, edit, soft delete and reporting
  - In-conversation search, blocking/unblocking from the details panel, and notification centre
  - Responsive WhatsApp-inspired workspace with dark navy/charcoal styling
  - Real API health status in the dashboard sidebar
- **Backend** (`backend/`): Spring Boot 3.5.16 / Java 17 modular monolith
  - `GET /api/v1/health` with database status, uptime and version
  - Session-cookie auth (BCrypt, CSRF, HttpOnly cookie) and self-scoped profiles
  - Direct and group conversations, message persistence, sequence-based cursor pagination,
    unread counts, membership periods and last-admin protection
  - Attachments with participant-scoped downloads, message edit/delete history, message search,
    reactions, reply references, blocks and reports
  - Authenticated STOMP `/ws`, private per-user fan-out, typing, presence, receipts and
    post-commit group membership events
  - Transactional outbox dispatched to Kafka for notification fan-out; presence is stored in
    Redis so it survives a backend restart
  - RFC 7807 error handling, request IDs, CORS and security baseline
  - JPA entities validated against the Flyway schema with `ddl-auto=validate`
- **Infrastructure**: PostgreSQL 16, Redis 7 and Kafka 3.9 via Docker Compose
  - Flyway migrations `V1`–`V9` (core schema, account status, message sequence, receipts, group
    membership history, transactional outbox, edit/delete and pin/mute columns, then attachments,
    reactions, reply references, blocks, reports and durable session rows)
  - Dockerfiles, Nginx proxy template, CI workflow and operational runbook

See [`docs/PRD.md`](docs/PRD.md) for the phase plan and [`docs/architecture.md`](docs/architecture.md)
for module boundaries and design decisions. The HTTP contract lives in
[`docs/api-documentation.md`](docs/api-documentation.md).

## Screenshots

![Dashboard](docs/screenshots/phase1-dashboard.png)
![Details Panel](docs/screenshots/phase1-details-panel.png)
![ChatSphere Screenshot 1](docs/screenshots/76d2a2bf-9239-45c0-81ec-b6acabd003a5.jpg)
![ChatSphere Screenshot 2](docs/screenshots/7cacff88-6b17-4ac5-8176-be63e86976f9.jpg)
![ChatSphere Screenshot 3](docs/screenshots/a20c2eb5-2a28-485b-b52c-dc773b9fa785.jpg)
![ChatSphere Screenshot 4](docs/screenshots/d8c599c4-e1a3-472a-916b-6ff77db88ddc.jpg)
![ChatSphere Screenshot 5](docs/screenshots/f6292c11-97db-4396-8aeb-107e7736a4c1.jpg)
![ChatSphere Screenshot 6](docs/screenshots/WhatsApp%20Image%202026-12-02%20at%202.06.37%20PM.jpeg)

## Prerequisites

- Java 17 (the Maven wrapper is included; no global Maven installation is required)
- Node.js 20+ and npm
- Docker Desktop with the Compose plugin
- PowerShell (commands below use Windows syntax)

## Configuration

```powershell
Copy-Item .env.example .env
```

Edit `.env` and replace every placeholder with a local development secret. `.env` is git-ignored;
only `.env.example` is tracked.

`POSTGRES_PORT` controls the **host** port for Compose PostgreSQL. The backend running on the host
derives its JDBC URL from that value, e.g. `POSTGRES_PORT=5433` gives
`jdbc:postgresql://localhost:5433/chatsphere`. If you set `SPRING_DATASOURCE_URL` explicitly, it
takes precedence. A native PostgreSQL already using port `5432` is a common reason to choose
`5433`.

## Run locally (recommended: host frontend + backend)

From the repository root:

```powershell
docker compose up -d postgres redis kafka
```

Then start the backend from `backend/`, exporting the same credentials from `.env`:

```powershell
cd backend
$env:SPRING_PROFILES_ACTIVE = 'dev'
$env:POSTGRES_PORT = '5433'          # use the value from .env
$env:POSTGRES_USER = 'chatsphere'
$env:POSTGRES_PASSWORD = 'chatsphere_local_dev'
.\mvnw.cmd spring-boot:run
```

Flyway applies `V1`–`V9` on boot; Hibernate validates every mapped entity against it. The API is
then available at <http://localhost:8080/api/v1/health>.

In a second terminal, start the frontend from `frontend/`:

```powershell
cd frontend
npm install
npm run dev
```

Open <http://localhost:5173>. The Vite dev server proxies `/api`, `/actuator` and `/ws` to
`http://localhost:8080`, so the dashboard sidebar can show live API health. The React Router
routes are:

| Route | Purpose |
|---|---|
| `/` | Landing page |
| `/login`, `/register` | Real session authentication |
| `/app` | Authenticated conversations, realtime messaging and groups |
| `/app/new-group` | Create a group, search users and select members |
| `/app/settings` | Authenticated profile settings |
| any other path | 404 page |

## Run the complete stack in Docker

```powershell
docker compose --profile full up --build
```

This builds and starts the backend and frontend alongside the infrastructure. The frontend is
served on `${FRONTEND_PORT}` (default `3000`) by Nginx and proxies API traffic to the backend
service on the Compose network. Use `docker compose ps` to check health and
`docker compose down` to stop containers without deleting data. See
[`docs/runbook.md`](docs/runbook.md) for safe resets and troubleshooting.

## Deploying the public demo

The repository ships a Render Blueprint (`render.yaml`) that provisions the API, the Nginx-served
frontend, Render Postgres and Render Key Value on one private network. One click applies it; no
secrets are typed by hand. See [`docs/deployment.md`](docs/deployment.md) for the exact steps and
the free-tier limits (cold starts, 30-day free Postgres, ephemeral uploads).

## Verification

### Backend

```powershell
cd backend
.\mvnw.cmd -B clean test              # DB-free unit/slice tests
.\mvnw.cmd -B verify                  # adds Testcontainers IT when Docker is available
```

A successful boot against PostgreSQL logs `Successfully applied 9 migrations ... now at version v9`
and `Initialized JPA EntityManagerFactory`. Check the migrations directly:

```powershell
docker compose exec postgres psql -U chatsphere -d chatsphere -c \
  "select version, description, success from flyway_schema_history order by installed_rank;"
```

### Frontend

```powershell
cd frontend
npm run typecheck
npm run lint
npm run test:run
npm run build
```

## Repository layout

```text
frontend/   React application, tests, Dockerfile and Nginx template
backend/    Spring Boot API, Maven wrapper, migrations and seed notes
docs/       PRD, architecture, database schema, API contract, ADRs, glossary, runbook
.env.example  Configuration template (no real secrets)
docker-compose.yml  Infrastructure by default; full app stack under the `full` profile
```

The contracts are [`docs/database-schema.md`](docs/database-schema.md) and
[`docs/api-documentation.md`](docs/api-documentation.md). Do not edit an applied migration; add a
new `V10__...` file instead.

## Phase status and limitations

- Registration, login/logout, profiles and user search are backed by real sessions and PostgreSQL.
- Direct conversations reuse one thread per user pair (`direct_key`); group conversations track
  roles, membership periods and per-message recipient counts. Duplicate sends are prevented by
  `clientMessageId`.
- STOMP over `/ws` delivers messages, receipts, typing and group membership events to private
  user queues. Removed members lose future delivery immediately; history reads are capped at
  their membership period's departure sequence.
- Attachments, message editing/deletion, search, reactions, replies, blocks and reports are
  persisted in PostgreSQL and enforced server-side; downloads require conversation membership.
- Notification fan-out goes through a transactional outbox drained by a scheduled dispatcher and
  consumed from Kafka. Delivery is at-least-once; the consumer is idempotent per event id.
- Presence is shared through Redis. Session state is in-memory on the backend, so horizontal
  scaling needs sticky sessions or a shared session store; there is no request rate limiting.
- A public demo deployment is configured through `render.yaml`; see
  [`docs/deployment.md`](docs/deployment.md).
