# ChatSphere — Product Requirements Document (PRD)

**Status:** Requirements baseline for parallel implementation · **Version:** 1.0 · **Date:** 2026-12-01
**Frozen inputs:** `docs/architecture.md`, `docs/database-schema.md`, `docs/api-documentation.md`, `.env.example`
**Status language:** ✅ = implemented in Phase 1 baseline; 🟡 = contract frozen, implementation planned in the stated phase. Nothing in this document claims a later phase is complete.

---

## 1. Product vision

ChatSphere is a portfolio-grade, real-time messaging web application that demonstrates **production engineering discipline**: durable messaging with correct reconnect/idempotency behaviour, explicit module boundaries, frozen API contracts, and a single-command, observable deployment. It is a working product, not a UI mock: every screen is backed by contracts that a reviewer can trace from React component → REST/STOMP contract → service → Flyway migration → test.

The product serves two real use cases: a small team coordinating work and a friend group coordinating plans. Both need the same core loop — find a person, open a thread, send a message that always arrives exactly once, and see who is around.

**Product principles**

1. Correctness before features: duplicate sends, dropped sockets, and multi-node fan-out are solved by design, not by retries in the UI.
2. Contracts before code: REST and STOMP shapes are frozen before frontend and backend agents work in parallel.
3. Degrade, don't crash: Redis or Kafka loss must not stop a message from being persisted and shown.
4. Reviewability: one command boots the stack; errors carry a `traceId`; every phase has an executable definition of done.

## 2. Target users and problem statement

| Segment | Need | Pain today |
|---|---|---|
| Small teams (3–20 people) | Fast project chatter with lightweight roles and read state | Thread sprawl across tools; no reliable "who saw it" signal |
| Friend groups (3–15 people) | One persistent group thread with presence and notifications | Ephemeral chats; missed messages after reconnect |
| Evaluators (engineers, recruiters, reviewers) | Inspect a credible end-to-end system | Demo apps with mocked data and no failure semantics |

**Problem:** casual messaging tools either over-engineer collaboration or lose messages on reconnect. ChatSphere must make delivery, idempotency, and authorization observable and testable while keeping the UI simple enough for a non-technical user.

## 3. Success metrics

Targets are post-Phase-4 measurement goals; instrumentation lands with the event/observability work in P4–P5.

| Metric | Target | Measurement |
|---|---|---|
| p95 message persist → broker fan-out, in-region | **< 300 ms** | Server timing around message service + publish, p95 weekly |
| Optimistic local render after send | < 100 ms | Client performance mark in dev/profiling build |
| WebSocket reconnect success within 60 s of a drop | **> 99%** | Client reconnect telemetry (attempts vs. successful re-subscribe) |
| Duplicate messages caused by a retried send | 0 | `ux_messages_client_id` dedupe counters; E2E retry test |
| `GET /conversations/{id}/messages` p95 | < 200 ms | REST timing, keyset pagination with `ix_messages_conversation_created` |
| Monthly availability (excl. planned maintenance) | 99.9% | `/actuator/health` probe history |
| Database-down signal | HTTP `503 DEGRADED` within one probe interval | `/api/v1/health` check |
| Refresh-token reuse accepted | 0 | Auth audit log on rotation/reuse detection |
| WCAG 2.1 AA critical violations on core flows | 0 | Automated axe check + manual keyboard pass in CI/QA |
| Local stack cold boot | One command | `docker compose --profile full up` from clean checkout |

## 4. Personas

| Persona | Context | Primary goal | Success looks like |
|---|---|---|---|
| **Maya Chen — team lead** (small software team) | Runs sprint coordination; needs decisions visible | Create a group, assign ownership, know who read a decision | Group thread with OWNER/ADMIN roles, read receipts, no duplicate messages |
| **Arjun Patel — friend-group organiser** | Plans weekends; members join from phones and laptops | Keep one persistent thread, see who is online, get notified after being offline | Presence, typing, in-app notifications, clean mobile layout |
| **Priya Nair — evaluator / power user** | Reviews the app for engineering credibility | Verify contracts, failure states, accessibility, and deployment | ProblemDetail + `traceId`, reconnect recovery, keyboard navigation, docs matching code |

## 5. Core user stories and acceptance criteria

### US-01 — Register an account (P2, 🟡 `POST /auth/register`)

- AC1: Submitting `displayName`, `username`, `email`, `password` returns `201 UserResponse`, starts a session and lands the user on `/app`.
- AC2: `username` is 3–32 chars matching `^[a-zA-Z0-9_]+$`; invalid fields show field-level messages from the ProblemDetail `errors[]` array.
- AC3: Duplicate username/email (case-insensitive) returns `409`; the API never reveals which account exists beyond the conflict field error.
- AC4: The password is hashed with BCrypt cost 12 and never appears in logs, responses, or error details.

### US-02 — Log in, refresh, log out (P2, 🟡 `/auth/login`, `/auth/refresh`, `/auth/logout`)

- AC1: `identifier` accepts email **or** username; wrong password and unknown account both return the same `401 "Invalid credentials"`.
- AC2: Login creates a server-side session; its id travels only in the `HttpOnly; SameSite=Lax` `CHATSPHERE_SESSION` cookie (30-minute idle timeout).
- AC3: Mutations require the `X-XSRF-TOKEN` header from the readable CSRF cookie; the session id is rotated on login and logout invalidates it server-side.
- AC4: Logout returns `204`, invalidates the session and clears the cookie. Remember-me is not supported.

### US-03 — Send a 1:1 message (P3, 🟡 `/conversations/direct`, STOMP `/app/.../send`)

- AC1: Starting a chat with a user from `GET /users/search?q=&limit=20` is idempotent: repeated calls return the same conversation via `direct_key` (two sorted user UUIDs joined by `:`).
- AC2: A text message carries a client-generated `clientMessageId` (UUID); TEXT content is 1–4,000 chars and appears optimistically before server confirmation.
- AC3: A retry with the same `clientMessageId` returns the original `MessageResponse`; no second row is created (`ux_messages_conversation_client_id`).
- AC4: History is read via `GET /conversations/{id}/messages?beforeSeq=150&limit=50`; the cursor envelope (`items`, `nextCursor`, `hasMore`) is respected and messages are ordered by the server-assigned sequence.
- AC5: A non-participant cannot read or send; the server checks the participant row on every request and returns `404` without disclosing thread existence.

### US-04 — Run a group chat with roles (P4; group/notification tables land in P3 per schema doc)

- AC1: A group has a required `title`, `type = GROUP`, and `direct_key = NULL`; 2..n participants are seeded on creation.
- AC2: Exactly one `OWNER` exists per group; `ADMIN` and `MEMBER` are the other roles on `conversation_participants`.
- AC3: Removing the last owner is rejected with `422 business-rule-violation`; removing a non-member returns `404` without leaking existence.
- AC4: Role-gated actions are enforced server-side, not hidden only in the UI.

### US-05 — See presence and typing (P3)

- AC1: Presence shows `ONLINE`, `AWAY`, or `OFFLINE` from Redis presence TTL, not from a polling database read; `users.status` is only the cold-read mirror.
- AC2: Client heartbeat refreshes `presence:{userId}` every 20 s against a 45 s TTL; disconnect removes the key and broadcasts `OFFLINE` on `/topic/presence`.
- AC3: Typing sends `{ "typing": true }` to `/app/conversations/{id}/typing`; `typing:{conversationId}:{userId}` has a 5 s TTL and is never persisted.
- AC4: When Redis is unavailable, presence degrades to "unknown" and chat remains usable.

### US-06 — Read receipts and unread badges (P4)

- AC1: `POST /conversations/{id}/read` with `{ "messageId": "…" }` advances `last_read_at`; the conversation list shows an unread badge derived from it.
- AC2: `message_receipts` stores per-recipient `delivered_at` and `read_at`; the sender sees delivered/read state on their own messages.
- AC3: Receipt updates fan out on `/topic/conversations/{id}`; a stale client converges after refresh without a special endpoint.

### US-07 — Find a message or person (user search P2; message search P5)

- AC1: `GET /users/search?q=&limit=20` prefix-matches username/display name and excludes the caller.
- AC2: Message search in P5 filters **already-loaded, authorised** conversations and messages by title/participant/content; it does not assume a server-side search endpoint (none is in the frozen v1 contract).
- AC3: No results renders the empty state from §9; a keyboard shortcut focuses the search field.
- AC4: Search never surfaces a conversation the caller is not a participant of.

### US-08 — Manage profile and settings (API P2/P4, UI P5)

- AC1: `PATCH /users/me` updates only `displayName`, `bio`, `avatarUrl`; unknown fields and invalid lengths produce `400` field errors.
- AC2: `PUT /users/me/password` requires `currentPassword` and revokes other sessions; the user is returned to login on the current session if it was revoked.
- AC3: `GET /auth/me` rehydrates the session on reload without storing the access token persistently.
- AC4: Settings expose account identity, profile fields, active-session/password change, and logout.

### US-09 — Receive notifications (P4)

- AC1: A message committed by another user produces an in-app notification delivered to `/user/queue/notifications`.
- AC2: Notifications are derived from Kafka `message.created` emitted **after** DB commit; a Kafka outage never blocks the send.
- AC3: `muted_until` on `conversation_participants` suppresses notification delivery while active; the message still appears in the thread.
- AC4: Errors on the socket arrive on `/user/queue/errors` as a ProblemDetail with `traceId`.

### US-10 — Moderate content (P4/P5)

- AC1: A group `ADMIN`/`OWNER` may soft-delete another member's message via `DELETE /messages/{id}`; an ordinary member may delete only their own.
- AC2: A soft-deleted message is rendered as a tombstone; its `content` is nulled by the service and `deletedAt` is set.
- AC3: A message whose sender account was deleted renders as "Deleted user" (`sender_id` is `NULL` via `ON DELETE SET NULL`).
- AC4: Attempts by non-participants return `404`, not `403`, so thread existence is not disclosed.

## 6. Functional requirements by module

Phase legend: **P1** foundation/landing/dashboard shell/schema · **P2** auth + profiles · **P3** direct conversations + persisted message history · **P4** realtime + presence + typing + groups + receipts + notifications · **P5** search/settings/hardening/QA · **P6** deployment/portfolio.

> Phase 3 as delivered in this repository implements direct threads, message persistence,
> sequence-based cursor pagination, unread counts and participant authorization over REST.
> Presence, typing, STOMP delivery and notifications remain contract-only.

| ID | Requirement | Phase |
|---|---|---|
| **Foundation** | | |
| FR-FND-1 | React 19/TS/Vite shell: Landing, Login, Register, Dashboard, Settings, NotFound routes; Tailwind v4 `@theme` tokens; design-system primitives | P1 |
| FR-FND-2 | V1 Flyway schema exactly as in `database-schema.md`; `ddl-auto=validate`; demo seed kept outside migrations | P1 |
| FR-FND-3 | ✅ Health endpoints + RFC 7807 ProblemDetail error contract with `traceId` and field errors | P1 |
| FR-FND-4 | Landing page and `/app` shell use labelled demo fixtures only, isolated from API code | P1 |
| **Auth** | | |
| FR-AUTH-1 | Register/login/logout/me; BCrypt cost 12; server-side session with HttpOnly cookie | P2 ✅ |
| FR-AUTH-2 | CSRF double-submit, session-fixation rotation, session invalidation on logout | P2 ✅ |
| FR-AUTH-3 | Uniform invalid-credentials response; no account enumeration | P2 |
| FR-AUTH-4 | Password change revokes other sessions; auth forms map `errors[]` to inputs | P2/P5 |
| FR-AUTH-5 | Rate limiting on auth endpoints (per IP + identifier) | P4 |
| **Users** | | |
| FR-USR-1 | Public profile `GET /users/{id}`; case-insensitive unique username/email; self excluded from search | P2 |
| FR-USR-2 | `PATCH /users/me` for display name, bio, avatar URL with Bean Validation | P2 |
| FR-USR-3 | `PUT /users/me/password` with current-password check | P2 |
| FR-USR-4 | User directory prefix search UI | P4 |
| FR-USR-5 | Settings screens and account lifecycle UX | P5 |
| **Conversations** | | |
| FR-CONV-1 | `GET /conversations?limit=50` sorted by recent activity, with unread counts and last message | P3 ✅ |
| FR-CONV-2 | `POST /conversations/direct` idempotent via `direct_key`; `GET /conversations/{id}` for participants | P3 ✅ |
| FR-CONV-3 | Conversation list with unread badge, last-message preview, keyboard-operable selection | P3 ✅ |
| FR-CONV-4 | Group metadata, participant summaries, and role-aware member management | P4 |
| **Messages** | | |
| FR-MSG-1 | Persist TEXT messages over REST; edits/deletes deferred to a later phase | P3 ✅ |
| FR-MSG-2 | Keyset history `beforeSeq=<sequence>&limit=50`, ordered by server sequence | P3 ✅ |
| FR-MSG-3 | Idempotent send keyed by `clientMessageId`; optimistic UI with reconciliation and retry | P3 ✅ |
| FR-MSG-4 | Soft delete, reply-to, tombstone and "Deleted user" rendering | P4 |
| FR-MSG-5 | Attachment fields exist in V1; upload UX/MIME sniffing/size limit/non-executable origin are hardening work (no frozen upload endpoint) | P5 |
| FR-MSG-6 | Search over loaded authorised data | P5 |
| **Groups** | | |
| FR-GRP-1 | Group create with title/description/avatar; exactly one OWNER; ADMIN/MEMBER roles | P4 |
| FR-GRP-2 | Role-gated member add/remove and message deletion; last-owner removal → `422` | P4 |
| FR-GRP-3 | `muted_until` per participant, surfaced in notification suppression | P4 |
| **Presence** | | |
| FR-PRS-1 | Redis `presence:{userId}` TTL 45 s, client heartbeat 20 s, `/topic/presence` broadcast | P3 |
| FR-PRS-2 | Redis `typing:{conversationId}:{userId}` TTL 5 s; never persisted | P3 |
| FR-PRS-3 | `users.status` / `last_seen_at` cold-read mirror updated on disconnect | P3 |
| **Notifications** | | |
| FR-NOT-1 | In-app notifications on `/user/queue/notifications`, toast centre, mute honouring | P4 |
| FR-NOT-2 | Errors on `/user/queue/errors` as ProblemDetail with `traceId` | P3 |
| **WebSocket** | | |
| FR-WS-1 | STOMP over native WebSocket at `/ws`; bearer header only (`access_token` query param rejected) | P3 |
| FR-WS-2 | Subscribe `/topic/conversations/{id}`, `/topic/presence`, user queues; membership check on subscribe **and** every frame | P3 |
| FR-WS-3 | Client reconnect with exponential backoff + jitter; missed messages via REST cursor | P3 |
| FR-WS-4 | Cross-node fan-out through Redis pub/sub; in-memory broker per node | P3 |
| **Event processing** | | |
| FR-EVT-1 | Outbox-style publish-after-commit for `message.created`, `conversation.created`, `user.registered` | P3/P4 |
| FR-EVT-2 | Kafka consumers for notifications/analytics/audit; bounded retry, no blocking of sends | P4 |
| FR-EVT-3 | Health/log/metric visibility for producer lag and consumer failures | P4/P5 |
| **Delivery** | | |
| FR-DPL-1 | Compose dev profile and `--profile full` prod-like build; Nginx SPA fallback + `/api`, `/ws` proxy | P6 |
| FR-DPL-2 | GitHub Actions: backend tests, frontend lint/tests/build; README runbook and portfolio walkthrough | P6 |

## 7. Non-functional requirements

| Category | Requirement / target |
|---|---|
| Performance | 10k concurrent WebSocket connections **per node** target; p95 persist → fan-out < 300 ms in-region; history p95 < 200 ms; presence/typing reads never hit Postgres |
| Availability | 99.9% monthly target; Postgres down → `503 DEGRADED` and requests fail with ProblemDetail; Redis down → chat works, presence "unknown", in-memory rate limits; Kafka down → sends unaffected, notification lag visible in metrics |
| Scalability | Stateless app nodes behind Nginx; horizontal scale via Redis fan-out; DB reads served by documented indexes; keyset (never offset) pagination for history and conversation list |
| Accessibility | WCAG 2.1 AA: semantic landmarks, visible focus rings, labelled controls, `aria-live` status/toasts, keyboard-operable conversation list, reduced-motion support, contrast-checked Tailwind tokens |
| Responsive | Mobile (<`md`): one pane at a time (list ↔ chat); ≥`md`: list + chat; ≥`2xl`: details panel persistent column, otherwise overlay |
| Security | See §10; Bearer auth in memory, HttpOnly refresh cookie, server-side authorization re-check, input validation, rate limits, safe uploads, no secrets in source |
| Privacy | Passwords never logged; error `detail` generic on `500`; resource existence hidden with `404`; no message content in logs/metrics; demo seed never loaded in production |
| Observability | `traceId` in ProblemDetail body, `X-Request-Id` header and MDC; structured logs; Actuator health; Kafka lag metrics; no stack traces to clients |
| Browser support | Evergreen Chrome, Edge, Firefox, Safari (latest two major versions); native WebSocket only, no SockJS fallback |
| Compatibility | UTF-8 JSON (`application/json; charset=utf-8`), ISO-8601 UTC timestamps, UUID v4 identifiers |

## 8. Application states matrix

| State | Trigger | What the user sees | Recovery |
|---|---|---|---|
| Empty | No conversations, no search results, no loaded messages | Friendly empty illustration/copy with actionable CTA ("Find a person", "Start a group"); never a blank pane | CTA opens user search/create group |
| Loading | Initial REST fetch, route transition | Skeleton list/window preserving layout; no layout shift; `aria-busy` on containers | Resolves to data or error state |
| Error | Non-2xx other than listed below | Inline banner with ProblemDetail `title`/`detail` and a "Retry" action; `traceId` shown as copyable support reference | Retry; success clears banner |
| Offline | Browser offline event | Persistent non-blocking "You're offline" strip; cached conversation list and loaded history remain readable; sends queued with pending marker | Reconnect/online event triggers refetch |
| Reconnecting | WebSocket close after a successful connection | "Reconnecting…" status with spinner; last known messages visible; no duplicate optimistic bubbles | Backoff + jitter re-subscribe, then REST cursor catch-up |
| Unauthorized | `401` or expired access token | Access token refresh attempted transparently once; on failure, redirect to `/login` with return path preserved; no data flash | Log in again |
| Forbidden / hidden | `403` or `404` on a thread | "Conversation unavailable" screen; no unique wording distinguishing "missing" from "not a participant" | Return to conversation list |
| 404 | Unknown route or resource | `NotFound` page with link to `/app`; resource-level 404 uses the same neutral copy | Navigate home |
| Rate-limited | `429` | Inline notice "Too many attempts — try again in a moment"; submit buttons disabled with countdown where `Retry-After` is available | Automatic retry after backoff |
| Degraded service | Health `503 DEGRADED` | Status banner "Some services are unavailable"; read views still work where possible | Clears when probe returns `UP` |

## 9. Security requirements

| Area | Requirement |
|---|---|
| Password storage | BCrypt cost 12 only; plaintext never logged or returned; password change revokes other sessions |
| Sessions | Server-side session, 30-minute idle timeout; id only in the `HttpOnly; SameSite=Lax` cookie; rotated on login, destroyed on logout |
| Transport/cookies | Refresh cookie `HttpOnly; Secure; SameSite=Strict` scoped to `/api/v1/auth`; CORS allow-list from `APP_CORS_ALLOWED_ORIGINS` with credentials only for this cookie |
| Authorization | Verify caller's `conversation_participants` row in the service layer on read, subscribe, and every inbound frame; group role checks server-side; never trust client-supplied conversation IDs |
| Input validation | Client-side schemas for UX, Bean Validation authoritative; max 4,000 chars TEXT; UUID/ISO-8601 parsing; field-level `400` ProblemDetail |
| Rate limiting | Redis-backed (P4) per-IP/identifier on login/register and per-user on send; in-memory fallback if Redis is down |
| XSS/SQLi/CSRF | React escaping plus strict output encoding; parameterised JPA queries only, no string-concatenated SQL; Bearer header for state changes, `SameSite=Strict` refresh cookie, origin allow-list; Spring Security headers incl. `X-Content-Type-Options`, frame denial, HSTS in prod |
| Uploads | MIME sniffing, size limit, non-executable origin, validated `attachment_mime`/`attachment_size_bytes`; no upload endpoint in the frozen v1 contract (hardening P5) |
| Secrets management | `.env` git-ignored; `.env.example` documents every variable; database credentials and session cookie settings come from the environment; no credentials in source, logs, or seed data |
| Error hygiene | RFC 7807 only; generic `500` detail; `traceId` correlates to server logs; no stack traces or user data in responses |

## 10. Out of scope for v1

| Excluded | Rationale |
|---|---|
| Voice/video calls | Different transport (WebRTC), signalling, and TURN infrastructure; would dilute the messaging-correctness goal |
| End-to-end encryption | Changes key management, search, and server-side receipt semantics; incompatible with current searchable TEXT storage |
| Native mobile apps | Responsive web covers the friend-group use case; native clients would multiply contract-test surface |
| Federation / multi-tenant orgs | Requires cross-instance identity and routing; out of scope for a single-deployment portfolio app |
| Server-side message search index | No frozen endpoint; P5 search is scoped to already-loaded authorised data |
| Global admin user bans / blocking UI | `users.role` and "404 if blocked" language exist in contracts, but no block/ban endpoint is frozen; moderation is group-scoped via roles |
| File upload pipeline | Schema fields are reserved, but no upload/storage contract is frozen; deferred to hardening |
| Audit dashboard and analytics UI | Kafka events are emitted; a consumer UI is not required for v1 success metrics |

## 11. Release phases and definitions of done

| Phase | Theme | Definition of done |
|---|---|---|
| **P1** | Foundation, landing/dashboard shell, V1 schema | Schema matches frozen doc exactly; `ddl-auto=validate` boots clean; health + ProblemDetail contracts covered by tests; routes/design tokens render; demo fixtures isolated from API code |
| **P2** | Auth + profiles | All five auth endpoints behave per contract; refresh rotation/reuse revocation tested; profile patch/password change validated; forms map field errors; unauthorized state implemented |
| **P3** | Real-time 1:1, presence, typing | STOMP send/receive with `clientMessageId` dedupe; membership re-check on subscribe and send; REST cursor catch-up after reconnect; Redis presence/typing TTLs and cross-node fan-out verified with 2 nodes |
| **P4** | Groups, receipts, notifications, Kafka | Group roles and last-owner rule tested; receipts advance `last_read_at`; post-commit Kafka events reach notification consumer; `muted_until` honoured; rate limits active; Kafka-down send test passes |
| **P5** | Search, settings, hardening, QA | Settings/search screens complete; accessibility audit clean on core flows; error/offline/reconnect/429 states verified; upload hardening and secrets review done; CI green with coverage gate |
| **P6** | Deployment + portfolio | One-command Compose `full` profile works from clean clone; Nginx SPA fallback and `/api` + `/ws` proxy verified; README runbook, ADRs, and demo walkthrough published; production-like health probes pass |

**Cross-phase exit rule:** no phase is "done" while its contracts diverge from `docs/api-documentation.md`, its schema diverges from `docs/database-schema.md`, or a user-visible state in §8 is unimplemented for a shipped flow.
