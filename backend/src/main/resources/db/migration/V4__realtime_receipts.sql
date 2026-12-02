-- V4__realtime_receipts.sql
-- Phase 4: per-recipient receipts already exist in V1. These indexes keep the realtime
-- delivery/read acknowledgements and sender status lookups cheap as history grows.

CREATE INDEX ix_receipts_message_delivered
    ON message_receipts (message_id, delivered_at);

CREATE INDEX ix_receipts_message_read
    ON message_receipts (message_id, read_at);

-- Used when a participant acknowledges a whole sequence range at once.
CREATE INDEX ix_messages_conversation_sender_seq
    ON messages (conversation_id, sender_id, sequence_number);
