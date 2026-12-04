# ChatSphere — API Documentation

Base URL: `/api/v1` (REST)
Content type: `application/json; charset=utf-8`

> **Status legend** — ✅ implemented · 🟡 contract only (later phase).

Implemented today: health, session authentication, profiles, user search, direct and group
conversations, message persistence/history, unread counts, authenticated STOMP delivery,
receipts, typing, presence, membership history and admin controls. Attachments, edits/deletes,
search and notifications are **not** implemented.

Unversioned aliases exist for the Phase 2/3 brief: `/api/auth/*` and `/api/users/*` map to the
same controllers, as do `/api/conversations/*`. `GET /api/v1/health` stays versioned.

---

## Authentication model

- Login creates a server-side HTTP session. Its id travels in the `CHATSPHERE_SESSION` cookie,
  which is `HttpOnly`, `SameSite=Lax`, `Secure` in the prod profile, and expires after 30 minutes
  of inactivity (`SESSION_TIMEOUT`).
- No token is returned in a response body and nothing is stored in `localStorage`.
- Mutations require a CSRF token. `GET /auth/csrf` always sets the readable `XSRF-TOKEN` cookie
  and returns the same raw value; the SPA sends it back in `X-XSRF-TOKEN`.
- Missing/expired session on a protected endpoint → `401 unauthenticated`. A CSRF failure on a
  protected endpoint is also `401` for anonymous callers; on `/auth/login|register` it is `403`.

---

## Error contract

All non-2xx responses use RFC 7807 `application/problem+json`:

```json
{
  "type": "https://chatsphere.dev/problems/validation-failed",
  "title": "Validation failed",
  "status": 400,
  "detail": "One or more fields are invalid.",
  "instance": "/api/v1/auth/register",
  "traceId": "b1f7c4c1c2a94f0e",
  "errors": [{ "field": "email", "message": "must be a well-formed email address" }]
}
```

| Status | `type` suffix | When |
|---|---|---|
| 400 | `validation-failed` | Bean Validation / malformed JSON / bad parameter |
| 401 | `unauthenticated` | No session, expired session, anonymous CSRF failure on a protected path |
| 401 | `invalid-credentials` | Wrong password or unknown account (identical body) |
| 403 | `forbidden` | CSRF failure on a public auth endpoint |
| 403 | `account-suspended` | Login attempted on a suspended account |
| 403 | `group-permission-denied` | Group operation requires an admin role |
| 404 | `not-found` | Resource absent **or** caller is not a participant |
| 409 | `conflict` | Duplicate email/username, client id reused in another thread |
| 422 | `business-rule-violation` | Well-formed but illegal (self conversation, non-text message) |
| 500 | `internal-error` | Unhandled failure; detail is generic |

`traceId` mirrors `X-Request-Id` and the MDC field used in logs.

---

## Health

### `GET /api/v1/health` ✅
Public liveness + database reachability.

```json
{
  "status": "UP",
  "service": "chatsphere-api",
  "version": "0.1.0",
  "timestamp": "2026-12-01T10:15:30Z",
  "database": "UP",
  "uptimeSeconds": 412
}
```

`503` with `"status": "DEGRADED"` when the database check fails.

---

## Auth (Phase 2) ✅

### `GET /auth/csrf`
Public. Sets `XSRF-TOKEN` and returns:

```json
{ "headerName": "X-XSRF-TOKEN", "parameterName": "_csrf", "token": "raw-token" }
```

### `POST /auth/register`
```json
{ "displayName": "Maya Chen", "username": "maya", "email": "maya@example.com", "password": "S3cure!pass" }
```
→ `201 UserResponse`, signed in. Duplicate username/email → `409` with `errors[0].field`.

Validation: display name 2–80, username 3–32 (`^[a-zA-Z0-9_]+$`), valid email, password 8–72 with
mixed case and a digit. BCrypt cost 12; the hash never leaves the server.

### `POST /auth/login`
```json
{ "identifier": "maya@example.com", "password": "S3cure!pass" }
```
`identifier` accepts email **or** username. Wrong password and unknown account both return the
same `401 invalid-credentials`. Suspended account → `403 account-suspended`.

### `POST /auth/logout`
`204`. Invalidates the session server-side and clears the cookie.

Remember-me is not supported: the session is a fixed 30-minute idle timeout.

---

## Users (Phase 2) ✅

| Method | Path | Description |
|---|---|---|
| `GET` | `/users/me` | Caller profile |
| `PUT` | `/users/me` | Update `displayName`, `username`, `bio`, `avatarUrl`; username conflicts → `409` |
| `GET` | `/users/search?q=&limit=20` | Active accounts only, prefix match on username/display name, excludes caller |

`UserResponse` contains every public column (`id`, `username`, `email`, `displayName`,
`avatarUrl`, `bio`, `role`, `status`, `accountStatus`, `lastSeenAt`, `createdAt`, `updatedAt`).
`UserSummary` is the compact form (`id`, `username`, `displayName`, `avatarUrl`) used in
conversations and messages.

---

## Conversations & messages (Phase 3) ✅

Every endpoint below is authenticated and participant-scoped. The caller id always comes from the
session; path ids are never trusted for authorization. A non-participant receives `404`.

| Method | Path | Description |
|---|---|---|
| `GET` | `/conversations?limit=50` | Caller's threads, newest activity first, with unread counts |
| `POST` | `/conversations/direct` | Body `{ "userId": "…" }`; idempotent, returns the existing thread |
| `GET` | `/conversations/{id}` | Thread metadata, participants and last message |
| `GET` | `/conversations/{id}/messages?beforeSeq=150&limit=50` | Keyset history, oldest→newest items |
| `POST` | `/conversations/{id}/messages` | Send a text message (retry-safe) |
| `POST` | `/conversations/{id}/read` | Advance the caller's `last_read_at`; `204` |

### `POST /conversations/direct`
```json
{ "userId": "0f0e8e0a-..." }
```
The direct thread is keyed by the two user UUIDs sorted lexicographically and joined with `:`
(`direct_key`, unique index). Repeated calls — from either participant — return the same thread,
and concurrent requests cannot create a second row.

→ `200 ConversationResponse`.

### `ConversationResponse`

```json
{
  "id": "1a2b...",
  "type": "DIRECT",
  "title": "Maya Chen",
  "otherUser": { "id": "0f0e...", "username": "maya", "displayName": "Maya Chen", "avatarUrl": null },
  "participants": [
    { "id": "0f0e...", "username": "maya", "displayName": "Maya Chen", "avatarUrl": null },
    { "id": "9b2a...", "username": "alex", "displayName": "Alex Morgan", "avatarUrl": null }
  ],
  "lastMessage": { "id": "…", "content": "Hello", "sequenceNumber": 1, "createdAt": "…", "status": "SENT" },
  "unreadCount": 2,
  "lastMessageAt": "2026-12-01T10:20:03Z",
  "createdAt": "2026-12-01T10:19:00Z",
  "updatedAt": "2026-12-01T10:20:03Z"
}
```

`unreadCount` counts messages from other participants created after the caller's `last_read_at`.

### `POST /conversations/{id}/messages`
```json
{
  "clientMessageId": "b0b9e6c1-6a4b-4b9f-9c45-1f2a6c0f0a11",
  "type": "TEXT",
  "content": "Ship it 🚀"
}
```
→ `201 MessageResponse` only after the row is flushed in the transaction. A retry with the same
`clientMessageId` returns the stored message and creates no second row (unique index on
`conversation_id, client_message_id`). Reusing a client id in a different conversation → `409`.
Only `TEXT` is accepted in this phase; blank/over-4000 characters → `400`.

### `MessageResponse`

```json
{
  "id": "9b2a...",
  "conversationId": "1a2b...",
  "sender": { "id": "0f0e...", "username": "maya", "displayName": "Maya Chen", "avatarUrl": null },
  "clientMessageId": "b0b9...",
  "sequenceNumber": 7,
  "type": "TEXT",
  "content": "Ship it 🚀",
  "editedAt": null,
  "deletedAt": null,
  "createdAt": "2026-12-01T10:20:03Z",
  "status": "SENT",
  "deliveredCount": 0,
  "readCount": 0,
  "recipientCount": 1
}
```

`recipientCount` is fixed when the message is sent, so later group joins/removals do not
reinterpret old receipts. `status` becomes `DELIVERED` or `READ` only when the recorded
recipient counts support it.

### Ordering and pagination

- `sequenceNumber` is assigned by the server inside the send transaction: the conversation row is
  locked, `MAX(sequence_number) + 1` is taken, and a unique `(conversation_id, sequence_number)`
  constraint is the backstop. Client timestamps never order messages.
- `GET …/messages` reads `sequence_number < beforeSeq` descending, takes `limit + 1`, then returns
  the page oldest→newest with:

```json
{ "items": [ … ], "nextCursor": "150", "hasMore": true }
```

Pass `nextCursor` back as `beforeSeq` for the next (older) page. `hasMore: false` ends the thread.

### Authorization

- Conversation list is derived from `conversation_participants` for the caller.
- Detail, send and read verify the active participant row; otherwise `404`.
- History additionally allows an eligible former group member to read up to the sequence stored
  when their membership period closed; messages after that are never returned.
- Anonymous calls are rejected by the security filter chain with `401`.
- `direct` rejects self-conversations with `422` and unknown/inactive users with `404`.

---

## Groups (Phase 5) ✅

All group endpoints are authenticated and use the same `/conversations` and
`/api/conversations` aliases. The creator is automatically `ADMIN`; other members start as
`MEMBER`. Only admins may update the group, add/remove members or change roles. A member cannot
remove an admin, and the last admin cannot leave, be demoted or be removed.

| Method | Path | Description |
|---|---|---|
| `POST` | `/conversations/groups` | Create a group; body includes title, description, avatarUrl and memberIds |
| `PUT` | `/conversations/{id}` | Update group title, description and image URL (admin only) |
| `POST` | `/conversations/{id}/members` | Add members by `userIds` (admin only) |
| `DELETE` | `/conversations/{id}/members/{userId}` | Remove a member (admin only) |
| `PUT` | `/conversations/{id}/members/{userId}/role` | Change role to `ADMIN` or `MEMBER` (admin only) |
| `POST` | `/conversations/{id}/leave` | Leave the group; last admin must transfer rights first |
| `GET` | `/conversations/{id}/members` | Active member list with roles and `joinedAt` |

### `POST /conversations/groups`
```json
{
  "title": "Weekend hiking",
  "description": "Trails and snacks",
  "avatarUrl": "https://example.com/group.png",
  "memberIds": ["0f0e...", "9b2a..."]
}
```
→ `201 ConversationResponse`. At least one member other than the creator is required. Duplicate
member ids are collapsed. Unknown or inactive users → `404`; blank titles → `400`.

### `ConversationResponse` additions for groups

`description`, `avatarUrl`, `participants`, `members` and `currentUserRole` are returned for group
threads. Each member includes `role` and `joinedAt`:

```json
{
  "id": "…",
  "type": "GROUP",
  "title": "Weekend hiking",
  "description": "Trails and snacks",
  "avatarUrl": null,
  "members": [
    { "id": "…", "username": "alice", "displayName": "Alice", "avatarUrl": null, "role": "ADMIN", "joinedAt": "…" }
  ],
  "currentUserRole": "ADMIN"
}
```

### Membership history and removal

Every join creates a `conversation_membership_periods` row with `joined_at`, `joined_sequence`
and role. Leave/removal closes it with `left_at`, `left_sequence`, `removed_by` and
`removal_reason`. The active roster stays in `conversation_participants`; removed users cannot
send, cannot see the group in their conversation list, and can read only messages at or below
their closed period's `left_sequence`. Removal broadcasts to the removed user's private queue so
an open client drops the thread immediately.

### Group realtime

Messages, receipts and typing are sent only to each active participant's private `/user/queue`
(`messages`, `receipts`, `typing`); membership changes use `/user/queue/group`. This means a
stale conversation-topic subscription held by a removed member receives no future message or
receipt data. Group receipts are stored per recipient and the response carries
`deliveredCount`, `readCount` and the fixed `recipientCount` for that message.

---

## Realtime (Phase 4) ✅

STOMP over native WebSocket at `/ws`; authentication is inherited from the HttpOnly session
cookie at the handshake. See the destination table below. Unauthorized conversation-topic
subscriptions close the STOMP session, and every SEND is authorized by the server.

| Direction | Destination | Purpose |
|---|---|---|
| Client → server | `/app/chat.send` | Persist then broadcast a text message |
| Client → server | `/app/chat.typing` | Typing start/stop lease |
| Client → server | `/app/chat.delivered` | Bulk delivery acknowledgement |
| Client → server | `/app/chat.read` | Bulk read acknowledgement |
| Client → server | `/app/presence.heartbeat` | Presence lease refresh |
| Server → client | `/user/queue/messages` | Message events, deduplicated by message id |
| Server → client | `/user/queue/receipts` | Delivery/read updates |
| Server → client | `/user/queue/typing` | Typing events |
| Server → client | `/user/queue/group` | Membership changes |

---

## Advanced messaging endpoints (Phase 9) ✅

All paths are under `/api/v1`, require an authenticated session and authorize per conversation.
An attachment or report touching a message the caller cannot read is rejected with `403`/`404`.

| Endpoint | Method | Purpose |
|---|---|---|
| `/attachments/upload?messageId=&durationMs=` | POST | Multipart upload against the caller's own message (50 MB limit) |
| `/attachments/download/{storageKey}` | GET | Authorized inline download for any conversation participant |
| `/attachments/conversation/{conversationId}` | GET | All attachments in a thread, for hydrating messages |
| `/attachments/message/{messageId}` | GET | Attachments for one message |
| `/attachments/delete/{attachmentId}` | PATCH | Uploader-only delete |
| `/reactions` | POST | Add reaction; duplicate emoji for the same user is idempotent (`409` with row) |
| `/reactions/remove/{messageId}` | PATCH | Remove the caller's reaction by emoji |
| `/reactions/conversation/{conversationId}` | GET | All reactions in a thread |
| `/reactions/message/{messageId}` | GET | Reactions for one message |
| `/replies` | POST | Link an existing reply message to its original |
| `/replies/conversation/{conversationId}` | GET | All reply links in a thread |
| `/replies/message/{messageId}` | GET | Reply link for one message |
| `/replies/original/{messageId}` | GET | Replies pointing at a message |
| `/blocks` | POST | Block a user (idempotent guard, no self-block) |
| `/blocks/{userId}` | DELETE | Unblock; blocker only |
| `/blocks/blocked` | GET | Blocked user ids for the caller |
| `/blocks/is-blocked/{userId}` | GET | Whether the caller blocked that user |
| `/reports` | POST | Report a message; one report per reporter+message |
| `/reports/my-reports` | GET | The caller's own reports |
| `/reports/status/{reportId}` | GET | Status, reporter only |
| `/reports/status/{reportId}` | PATCH | Mark resolved, reporter only |
| `/sessions/active` | GET | Active device rows for the caller |
| `/sessions/{sessionId}` | DELETE | Revoke a session row owned by the caller |
| `/sessions/revoke-all-except/{sessionId}` | POST | Revoke the caller's other session rows |

**Blocking is enforced on send:** for a `DIRECT` conversation, if either participant has blocked
the other, `POST /conversations/{id}/messages` returns `422` and no row is written.

Storage notes: attachments are written under `app.attachment.storage-path` (default
`./attachments`) with generated storage keys; responses expose `downloadUrl`.

### Still open 🟡

- Message search is available from the chat header; results jump to the matching message when it is already loaded in the thread.
- `user_sessions` rows are not yet issued by login, so the session endpoints return an empty list
  and revoking a row does not invalidate the HTTP session. Multi-device revocation needs a
  session-id filter before it can be exposed as a working device manager.
- Reactions, replies and attachments are polled by the open thread (15–30 s) instead of being
  pushed over STOMP.

---

## Frontend integration notes

- `VITE_API_BASE_URL` defaults to `/api/v1`; Vite proxies `/api` to `http://localhost:8080`.
- `src/lib/api/client.ts` sends `credentials: 'include'`, bootstraps `/auth/csrf` on the first
  mutation, retries once on a stale CSRF token, and maps ProblemDetail to `ApiError`.
- TanStack Query owns server state (`conversations`, `messages`, `user-search`); Zustand owns
  ephemeral UI state plus the optimistic outbox (`useChatStore`).
- A failed send stays in the outbox with status `FAILED`; Retry reuses the same
  `clientMessageId`, so the server cannot duplicate the message.
