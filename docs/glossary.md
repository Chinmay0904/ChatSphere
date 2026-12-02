# ChatSphere — Glossary

Domain and implementation terms used across the PRD, API docs, schema, and ADRs. Where a term has a phase, the phase is the planned implementation stage, not a claim of completion.

| Term | Meaning |
|---|---|
| **Conversation** | A thread in `conversations`; either `DIRECT` (exactly two participants) or `GROUP` (2..n). |
| **Direct conversation** | A 1:1 thread identified by a `direct_key`; repeated creates return the same row. |
| **Group conversation** | A named thread with a required `title`, `direct_key = NULL`, and OWNER/ADMIN/MEMBER roles. |
| **Participant** | A row in `conversation_participants` linking a user to a conversation; carries role, `last_read_at`, `muted_until`. |
| **direct_key** | Canonical key `"<lower-uuid>:<higher-uuid>"` for DIRECT threads; unique index prevents duplicate 1:1 chats under concurrency. |
| **Message** | A row in `messages` with `type` TEXT/IMAGE/FILE/SYSTEM; belongs to a conversation; sender may become `NULL`. |
| **clientMessageId** | Client-generated UUID idempotency key; unique per sender, so retries return the original message. |
| **Message payload** | Shared `SendMessageRequest` DTO used by both REST `POST /messages` and STOMP `/app/.../send`. |
| **Receipt** | A `message_receipts` row recording per-recipient `delivered_at` / `read_at` (Phase 4 UI). |
| **last_read_at** | Participant-level read cursor driving unread badges; advanced by `POST /conversations/{id}/read`. |
| **Presence** | Ephemeral online state from Redis `presence:{userId}` TTL keys; `users.status` is only a cold-read mirror. |
| **Typing** | Ephemeral signal in `typing:{conversationId}:{userId}` with a 5 s TTL; never persisted. |
| **Heartbeat** | Client refresh of the 45 s presence TTL every 20 s. |
| **Outbox** | Publish-after-commit pattern: durable events are emitted only after the database transaction succeeds (Kafka side effects). |
| **Event** | `message.created`, `conversation.created`, or `user.registered`; consumed for notifications/analytics/audit, never for chat delivery. |
| **Keyset pagination** | Cursor-based paging on `(created_at, id)` descending; used for message history and conversation lists instead of `OFFSET`. |
| **Cursor** | Opaque `"<ISO-8601>|<uuid>"` token in the pagination envelope (`items`, `nextCursor`, `hasMore`). |
| **ProblemDetail** | RFC 7807 `application/problem+json` error body with `title`, `status`, `detail`, `traceId`, and optional `errors[]`. |
| **traceId** | Correlation identifier shared by the error body, `X-Request-Id` header, and server MDC. |
| **AuthResponse** | Login/register result: `accessToken`, `tokenType`, `expiresIn`, `user`; access token lives in memory only. |
| **Refresh rotation** | Issuing a new hashed refresh token on `/auth/refresh` and revoking the previous one; reuse triggers revocation. |
| **Fan-out** | Delivering one frame to all subscribers of a conversation via the in-memory broker and Redis pub/sub across nodes. |
| **Soft delete** | Setting `deleted_at` and nulling `content`; the message remains as a tombstone for history integrity. |
| **DEGRADED** | Health state returned as `503` when the database check fails; distinct from an application crash. |
| **Demo fixture** | Clearly-labelled presentation data in `src/data/demo/`, isolated from API code and never a Flyway migration. |
