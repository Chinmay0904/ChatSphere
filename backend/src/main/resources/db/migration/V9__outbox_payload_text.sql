-- V9__outbox_payload_text.sql
-- The outbox entity maps payload as String/TEXT, but databases created from the earlier
-- V6 revision hold jsonb. Convert in place so Hibernate's ddl-auto=validate can boot.

ALTER TABLE outbox_events
    ALTER COLUMN payload TYPE TEXT USING payload::text;
