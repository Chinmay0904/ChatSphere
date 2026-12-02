-- V3__message_sequence.sql
-- Phase 3: every message gets a per-conversation, gap-free-enough sequence number that is
-- allocated inside the same transaction as the insert (conversation row is locked).
ALTER TABLE messages
    ADD COLUMN sequence_number BIGINT;

-- Backfill any rows created before this migration (normally none in a fresh install).
WITH ranked AS (
    SELECT id,
           row_number() OVER (PARTITION BY conversation_id ORDER BY created_at, id) AS rn
    FROM messages
)
UPDATE messages m
SET sequence_number = ranked.rn
FROM ranked
WHERE m.id = ranked.id;

ALTER TABLE messages
    ALTER COLUMN sequence_number SET NOT NULL;

-- Ordering is authoritative on the server: (conversation_id, sequence_number) is unique and
-- drives keyset pagination instead of client timestamps.
ALTER TABLE messages
    ADD CONSTRAINT ux_messages_conversation_sequence UNIQUE (conversation_id, sequence_number);

CREATE INDEX ix_messages_conversation_seq
    ON messages (conversation_id, sequence_number DESC);

-- Retry safety is scoped to the conversation: the same client key in another thread is a
-- different message, while a retry of the same send resolves to the stored row.
CREATE UNIQUE INDEX ux_messages_conversation_client_id
    ON messages (conversation_id, client_message_id)
    WHERE client_message_id IS NOT NULL;
