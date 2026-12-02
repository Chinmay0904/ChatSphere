# ChatSphere — Architecture

**Status:** Phases 1–5 implemented · **Style:** modular monolith · **Last updated:** 2026-12-01

## 1. Goals and constraints

ChatSphere is a real-time messaging product built to demonstrate production engineering, not a
UI mock. The architecture optimises for:

1. **Correct real-time behaviour** under reconnects, duplicate sends and multiple server instances.
2. **Clear module boundaries** so the monolith can be split later *if* scale demands it.
3. **Operability** — one command to boot the stack, health probes, migrations, structured errors.
4. **Reviewability** — contracts frozen before code, explicit ownership, tests that run in CI.

Phase 5 includes group creation, admin/member roles, member management, membership history and
bounded historical access. Attachments, message editing/search, notifications, rate limiting and
distributed presence remain later phases.

## 2. System context

```
┌──────────────────────┐        HTTPS / REST          ┌──────────────────────────────┐
│  React SPA (Vite)    │ ───────────────────────────► │  Spring Boot modular monolith │
│  React 19 · TS       │                              │  REST + STOMP + Actuator      │
│  TanStack Query      │ ◄─────────────────────────── │                              │
│  Zustand · Router    │        WSS / STOMP           │  ┌──────────┐  ┌───────────┐  │
└──────────────────────┘                              │  │ Postgres │  │   Redis   │  │
                                                      │  └──────────┘  └───────────┘  │
                                                      │        │             ▲        │
                                                      │        ▼             │        │
                                                      │  ┌──────────┐        │        │
                                                      │  │  Kafka   │────────┘        │
                                                      │  └──────────┘                 │
                                                      └──────────────────────────────┘
```

| Concern | Technology | Responsibility |
|---|---|---|
| UI | React 19, TypeScript, Vite, Tailwind v4 | Presentation, client state, optimistic UI |
| Server state | TanStack Query | Caching, retries, invalidation of REST data |
| Ephemeral UI state | Zustand | Active conversation, panels, drafts, toasts |
| API | Spring Boot 3.5 (Java 17), Spring MVC | REST, validation, authorization |
| Realtime | Spring WebSocket + STOMP | Low-latency message/presence/typing fan-out |
| Persistence | PostgreSQL 16 + Flyway + JPA | Durable users, conversations, messages |
| Ephemeral shared state | Redis 7 | Presence TTL keys, typing, rate limits, pub/sub fan-out |
| Async events | Apache Kafka 3.9 (KRaft) | Notifications, analytics, audit — **after** commit |
| Packaging | Docker / Compose / Nginx | Reproducible dev + prod-like deployment |

## 3. Backend module boundaries

One deployable, packages under `com.chatsphere`:

| Package | Owns | Allowed dependencies |
|---|---|---|
| `auth` | Registration, login/logout, session establishment | `user`, `common`, `exception` |
| `user` | Profiles, search, account lifecycle | `common`, `exception` |
| `conversation` | Threads, participants, read state | `user`, `message` (events only) |
| `message` | Message persistence, history, edits/deletes | `conversation`, `user`, `common` |
| `group` | Group lifecycle, roles, invites | `conversation`, `user` |
| `presence` | Redis presence/typing | `user` (ids only) |
| `notification` | In-app + Kafka-driven notifications | `conversation`, `user` |
| `websocket` | STOMP config, inbound handlers, outbound fan-out | all domain modules via services |
| `event` | Kafka producers/consumers, outbox-style publish-after-commit | domain events |
| `config` | Security, CORS, Jackson, OpenAPI, async | — |
| `exception` | `ApiException` hierarchy, `GlobalExceptionHandler` | `common` |
| `common` | IDs, pagination, clock, health, ProblemDetail helpers | — |

**Rules**

- Controllers never touch repositories; services never return JPA entities across the HTTP/STOMP
  boundary — DTO records only.
- A module exposes *services* (or narrowly-scoped query ports) to other modules, never its
  repositories or entities.
- Cross-module side effects (notifications, analytics) use application events → Kafka, never a
  synchronous call chain, so a slow consumer cannot block message sends.
- `conversation` and `message` are separate modules but share one transaction boundary where
  needed (`last_message_at` update + message insert).
- Empty modules in Phase 1 contain `package-info.java` stating their contract and phase.

### Request lifecycle

```
HTTP → SecurityFilterChain (session + CSRF) → @RestController (Bean Validation)
     → @Service (@Transactional, authorization re-check) → Repository → PostgreSQL
     → DTO mapping → ProblemDetail on failure (traceId, no stack traces)
```

Authorization is **always** enforced server-side by verifying the caller's participant row for the
conversation — never by trusting a conversation ID supplied by the client.

## 4. Real-time design (Phases 4–5 implemented)

- **Transport:** STOMP over native WebSocket at `/ws`; no SockJS fallback needed for evergreen
  browsers.
- **Authenticate:** the WebSocket handshake inherits the existing HttpOnly session cookie; a
  channel interceptor authorizes CONNECT, SUBSCRIBE and SEND.
- **Subscribe:** conversation-topic subscriptions are checked against the active roster; user
  queues are private by principal. Group events are delivered only to active participants'
  `/user/queue/*` so a removed member's stale topic subscription receives no future data.
- **Send:** `/app/chat.send` → validate membership → persist and flush in a transaction → fan out
  only after the transaction commits. Failed writes never reach the client as `SENT`.
- **Receipts:** sequence-based bulk acknowledgements upsert per-recipient rows; sender status is
  derived from the fixed `recipient_count` captured at send time.
- **Presence:** in-memory adapter behind `PresenceService` in this single-instance phase:
  per-session leases, 45 s stale timeout, multi-session online semantics. Phase 6 can replace the
  adapter with Redis without changing callers.
- **Typing:** in-memory lease (~4 s), debounced starts, auto-expiry to `TYPING_STOPPED`; never
  persisted.
- **Group membership:** `conversation_participants` is the active roster;
  `conversation_membership_periods` keeps joined/left sequences and removal metadata. A removed
  member can read only messages at or below the closed period's `left_sequence`.
- **Fan-out across instances:** Redis pub/sub (or Kafka consumer per instance) relays frames so a
  sender on node A reaches a subscriber on node B. The STOMP broker is in-memory per node.
- **Message persistence today:** REST send locks the conversation row, assigns the next
  per-conversation sequence and returns only after flush. A retry with the same
  `clientMessageId` returns the stored row (`conversation_id, client_message_id` unique). History
  is read with `sequence_number < beforeSeq`, not timestamps.
- **Kafka is never on the latency path** for chat delivery. It carries
  `message.created`, `conversation.created`, `user.registered` for notifications and analytics.

## 5. Frontend architecture

```
src/
  app/          router, providers (QueryClient, Toast, ErrorBoundary)
  pages/        Landing, Login, Register, Dashboard, Settings, NotFound
  components/
    ui/         design-system primitives (Button, Input, Logo, Avatar, Badge…)
    landing/    marketing sections
    app/        AppSidebar, ConversationList, ChatWindow, NewChatDialog, RightInfoPanel…
  stores/       Zustand UI state and the optimistic send outbox
  lib/          api client, conversation/auth endpoints, validation, formatting
  types/        shared domain types mirroring API contracts
```

- **Server state vs UI state:** TanStack Query owns conversations, cursor-paginated messages and
  user search; Zustand owns active-thread/panel state and the optimistic outbox. No demo fixtures
  remain in production code.
- **Routing:** `react-router-dom` data router; `/app` shell with nested routes; `NotFound` fallback.
- **Design system:** Tailwind v4 `@theme` tokens (colour, typography, radii, shadows) consumed by
  primitives; no ad-hoc hex values in components.
- **Accessibility:** semantic landmarks, visible focus rings, labelled controls, `aria-live` status
  messages, keyboard-operable conversation list, reduced-motion support.
- **Responsive:** mobile shows one pane at a time (list ↔ chat); ≥`md` shows list + chat; ≥`2xl`
  adds the details panel as a persistent column, otherwise it becomes an overlay.

## 6. Failure handling

| Failure | Behaviour |
|---|---|
| PostgreSQL unavailable | App starts, `/health` returns `503 DEGRADED`, migrations retry per Flyway config; requests fail with `503` ProblemDetail |
| Redis unavailable (Phase 3) | Presence degrades to "unknown"; chat still works; rate limits fall back to in-memory |
| Kafka unavailable | Messages still send; producer retries with bounded backoff; notification lag surfaces in logs/metrics |
| WebSocket drop | Client reconnects with exponential backoff + jitter; missed messages fetched via REST cursor |
| Duplicate send | `client_message_id` uniqueness → original message returned |
| Validation error | Field-level ProblemDetail mapped onto form inputs |

## 7. Security baseline

- BCrypt (cost 12) password hashing; authentication is a server-side session whose id lives in
  the `HttpOnly; SameSite=Lax` `CHATSPHERE_SESSION` cookie (30-minute idle timeout).
- CSRF double-submit via the readable `XSRF-TOKEN` cookie and `X-XSRF-TOKEN` header; the session id
  is rotated on login and invalidated on logout. No token is stored in JavaScript.
- Input validation on both sides; Bean Validation is authoritative.
- CORS allow-list from `APP_CORS_ALLOWED_ORIGINS`; credentials enabled only for the auth cookie.
- Security headers via Spring Security (`X-Content-Type-Options`, frame denial, HSTS in prod).
- No secrets in source; `.env` git-ignored, `.env.example` documents every variable.
- Rate limiting (Phase 4) at the gateway/Redis layer for auth and send endpoints.
- Uploaded files (Phase 4) validated by MIME sniffing, size limit, and served from a non-executable
  origin.

## 8. Deployment topology

**Local/dev:** Docker Compose brings up Postgres, Redis, Kafka; backend and frontend run on the
host for fast reload (`mvnw spring-boot:run`, `npm run dev`), with Vite proxying `/api`.

**Prod-like:** Compose profile `full` builds both Dockerfiles; Nginx serves the SPA, falls back to
`index.html`, and reverse-proxies `/api` and `/ws` to the backend. The backend runs as a non-root
user on a JRE-only image. CI (GitHub Actions) runs backend tests, frontend lint/tests/build.

## 9. Decisions recorded as ADRs

- `docs/adr/0001-modular-monolith.md`
- `docs/adr/0002-contract-first-integration.md`
- `docs/adr/0003-kafka-off-the-hot-path.md`
