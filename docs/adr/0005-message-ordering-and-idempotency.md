# ADR 0005 — Server-assigned message sequence and retry-safe sends

- **Status:** Accepted (Phase 3)

## Context

Messages must be ordered consistently across clients, survive reloads, paginate efficiently and be
safe to retry after a network failure. Reliance on browser timestamps or auto-increment ids would
let clock skew reorder history, and a retried POST could create a duplicate message.

## Decision

1. **Per-conversation sequence.** `messages.sequence_number` is a `BIGINT` assigned by the server
   inside the send transaction. The conversation row is locked (`SELECT … FOR UPDATE`), the next
   value is `MAX(sequence_number) + 1`, and `UNIQUE (conversation_id, sequence_number)` is the
   concurrency backstop. `created_at` is informational, never the ordering key.
2. **Keyset pagination.** History reads `sequence_number < beforeSeq` ordered descending, takes
   `limit + 1` rows to compute `hasMore`, then reverses the page for rendering. The cursor is the
   oldest sequence in the page and is opaque to the client (`nextCursor`).
3. **Idempotency.** Every send carries a browser-generated `clientMessageId` UUID. A partial unique
   index on `(conversation_id, client_message_id)` guarantees at most one row per attempt, and the
   service returns the existing row when the key is retried. Sender id is stored separately, so
   the same client id in another conversation is rejected as a conflict.
4. **Commit before confirmation.** The response DTO is built only after `saveAndFlush` inside the
   transaction, and `conversations.last_message_at` is updated in the same transaction.
5. **Direct conversation uniqueness.** `direct_key` is the two user UUIDs sorted lexicographically
   and joined with `:`, protected by a partial unique index. Creation uses
   `INSERT … ON CONFLICT DO NOTHING`, so concurrent requests cannot create duplicate threads.

## Consequences

- Ordering is deterministic and pagination stays index-only on
  `(conversation_id, sequence_number)`.
- Sends to the same conversation serialize briefly on the conversation row; acceptable at this
  scale and removable later with a per-conversation counter table or `sequence_number` allocation
  table.
- The client can safely retry with the same key; the UI keeps failed messages in an outbox and
  retries with the original `clientMessageId`.
- No realtime push exists yet: the client refetches history after a send and on reload.
