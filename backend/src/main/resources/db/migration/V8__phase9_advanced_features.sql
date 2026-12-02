-- V8__phase9_advanced_features.sql: Attachments, reactions, replies, blocking, reporting, multi-device sessions

-- ============================================
-- ATTACHMENTS
-- ============================================
CREATE TABLE attachments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    message_id UUID NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    original_filename VARCHAR(255) NOT NULL,
    mime_type VARCHAR(128) NOT NULL,
    size_bytes BIGINT NOT NULL,
    storage_key VARCHAR(255) NOT NULL UNIQUE,
    thumbnail_key VARCHAR(255),
    duration_ms BIGINT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_by UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX ix_attachments_message ON attachments (message_id);
CREATE INDEX ix_attachments_created_by ON attachments (created_by);

-- ============================================
-- REACTIONS
-- ============================================
CREATE TABLE reactions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    message_id UUID NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    emoji VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_reactions_user_message_emoji UNIQUE (user_id, message_id, emoji)
);

CREATE INDEX ix_reactions_message ON reactions (message_id);
CREATE INDEX ix_reactions_user ON reactions (user_id);

-- ============================================
-- REPLY REFERENCES
-- ============================================
CREATE TABLE reply_references (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    message_id UUID NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    original_message_id UUID NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    quoted_preview VARCHAR(500) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX ix_reply_references_message ON reply_references (message_id);
CREATE INDEX ix_reply_references_original ON reply_references (original_message_id);

-- ============================================
-- BLOCKS
-- ============================================
CREATE TABLE blocks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    blocker_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    blocked_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_blocks_unique UNIQUE (blocker_id, blocked_user_id)
);

CREATE INDEX ix_blocks_blocker ON blocks (blocker_id);
CREATE INDEX ix_blocks_blocked ON blocks (blocked_user_id);

-- ============================================
-- REPORTS
-- ============================================
CREATE TABLE reports (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reporter_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    reported_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    message_id UUID NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    reason TEXT NOT NULL,
    review_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    resolved_at TIMESTAMPTZ
);

CREATE INDEX ix_reports_reporter ON reports (reporter_id);
CREATE INDEX ix_reports_reported_user ON reports (reported_user_id);
CREATE INDEX ix_reports_message ON reports (message_id);
CREATE INDEX ix_reports_status ON reports (review_status);

-- ============================================
-- USER SESSIONS (multi-device)
-- ============================================
CREATE TABLE user_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    session_token VARCHAR(64) NOT NULL UNIQUE,
    device_name VARCHAR(255),
    ip_address VARCHAR(45),
    last_activity_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX ix_user_sessions_user ON user_sessions (user_id);
CREATE INDEX ix_user_sessions_token ON user_sessions (session_token);