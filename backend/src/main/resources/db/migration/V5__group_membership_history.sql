-- V5__group_membership_history.sql
-- Phase 5: durable membership history with role, join/leave sequence and removal metadata.
-- conversation_participants remains the active roster; a closed period is never deleted.

CREATE TABLE conversation_membership_periods (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id  UUID NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    user_id          UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role             VARCHAR(16) NOT NULL CHECK (role IN ('OWNER', 'ADMIN', 'MEMBER')),
    joined_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    left_at          TIMESTAMPTZ,
    joined_sequence  BIGINT NOT NULL DEFAULT 0,
    left_sequence    BIGINT,
    removed_by       UUID REFERENCES users(id) ON DELETE SET NULL,
    removal_reason   VARCHAR(32) CHECK (removal_reason IN ('LEFT', 'REMOVED')),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_membership_period_order
        CHECK (left_at IS NULL OR left_at >= joined_at),
    CONSTRAINT chk_membership_sequence_order
        CHECK (left_sequence IS NULL OR left_sequence >= joined_sequence)
);

CREATE INDEX ix_membership_conversation_user
    ON conversation_membership_periods (conversation_id, user_id, joined_at);

-- The access check for a departed member reads their most recent closed period.
CREATE INDEX ix_membership_user_periods
    ON conversation_membership_periods (user_id, conversation_id, joined_at DESC);

CREATE INDEX ix_membership_open
    ON conversation_membership_periods (conversation_id, user_id)
    WHERE left_at IS NULL;

CREATE INDEX ix_participants_conversation_role
    ON conversation_participants (conversation_id, role);

CREATE INDEX ix_participants_user_active
    ON conversation_participants (user_id);

-- Backfill active participants so existing direct threads keep their access window.
INSERT INTO conversation_membership_periods
    (conversation_id, user_id, role, joined_at, joined_sequence, left_sequence, removal_reason)
SELECT p.conversation_id, p.user_id, p.role, p.joined_at, 0, NULL, NULL
FROM conversation_participants p;

-- A message's recipient count is fixed when it is sent. Later joins/removals must not make an
-- old group message appear partially unread forever.
ALTER TABLE messages
    ADD COLUMN recipient_count INTEGER NOT NULL DEFAULT 0
        CHECK (recipient_count >= 0);

UPDATE messages m
SET recipient_count = greatest(
    0,
    (SELECT count(*) FROM conversation_participants p
     WHERE p.conversation_id = m.conversation_id) - 1
);
