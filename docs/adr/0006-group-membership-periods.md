# ADR 0006 — Group membership periods and private-queue fan-out

- **Status:** Accepted
- **Date:** 2026-12-01

## Context

Phase 5 adds group conversations, admin/member roles, removal, leave and role changes. Two
requirements conflict with a naive implementation:

1. **Historical access:** a removed member should still be able to read the messages from their
   authorized membership window, but never messages after removal.
2. **Immediate revocation:** a removed member may still hold a STOMP subscription. A broadcast to
   `/topic/conversations/{id}` would leak future messages to that socket.

`conversation_participants` is the active roster and has a composite primary key, so it cannot
represent multiple join periods for the same user.

## Decision

- Keep `conversation_participants` as the **active roster**. Group authorization and fan-out read
  only this table.
- Add `conversation_membership_periods`, one row per authorized window:
  `joined_at`, `left_at`, `joined_sequence`, `left_sequence`, `role`, `removed_by`,
  `removal_reason`.
- On leave/removal, close the open period at the current message sequence and delete the active
  participant row. History reads for a former member are admitted only up to `left_sequence`.
- Fix `messages.recipient_count` at send time. Membership changes must not reinterpret old
  delivery/read summaries.
- Deliver messages, receipts and typing **only to each active participant's private
  `/user/queue/*`**. Conversation topics remain protected at subscribe time, but carry no
  sensitive data, so a stale subscription cannot receive future group traffic. Group membership
  changes go to `/user/queue/group`, including a final removal event for the removed user.

## Consequences

- Removal is effective for future messages and events without relying on closing a browser
  socket. A stale topic subscription is harmless.
- Membership history is auditable and supports rejoining with separate periods.
- Fan-out performs one lookup of active usernames per event. At this scale that is cheap; Phase 6
  can move fan-out/presence to Redis pub/sub without changing the authorization model.
- A former member can only reach their historical window by conversation id; the conversation no
  longer appears in their list.
