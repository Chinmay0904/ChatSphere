-- V6__transactional_outbox.sql
-- Transactional outbox for reliable Kafka event publishing.
-- Events are written in the same transaction as the business change; a dispatcher
-- reads unpublished rows and publishes them to Kafka after commit.

CREATE TABLE outbox_events (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_type VARCHAR(64)  NOT NULL,
    aggregate_id  UUID         NOT NULL,
    event_type    VARCHAR(128) NOT NULL,
    topic         VARCHAR(128) NOT NULL,
    payload       TEXT         NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    published_at  TIMESTAMPTZ,
    attempts      INTEGER      NOT NULL DEFAULT 0,
    last_error    TEXT
);

-- Index for the dispatcher: unpublished rows, oldest first.
CREATE INDEX ix_outbox_unpublished
    ON outbox_events (created_at ASC)
    WHERE published_at IS NULL;

-- Index for tracing events by aggregate.
CREATE INDEX ix_outbox_aggregate
    ON outbox_events (aggregate_type, aggregate_id);

-- Notifications table for persistent in-app notifications.
CREATE TABLE notifications (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type          VARCHAR(32) NOT NULL CHECK (type IN ('NEW_MESSAGE', 'NEW_GROUP_MESSAGE', 'GROUP_MEMBER_ADDED', 'GROUP_UPDATED')),
    title         VARCHAR(120) NOT NULL,
    body          TEXT,
    conversation_id UUID REFERENCES conversations(id) ON DELETE CASCADE,
    message_id    UUID REFERENCES messages(id) ON DELETE SET NULL,
    read_at       TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_notifications_user_unread
    ON notifications (user_id, created_at DESC)
    WHERE read_at IS NULL;

CREATE INDEX ix_notifications_user_all
    ON notifications (user_id, created_at DESC);
