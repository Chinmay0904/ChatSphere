-- V7__phase7_features.sql: Add fields for editing, deletion, pinning, archiving, muting

-- Add columns to conversations table for pinning and archiving
ALTER TABLE conversations ADD COLUMN IF NOT EXISTS pinned_at TIMESTAMPTZ;
ALTER TABLE conversations ADD COLUMN IF NOT EXISTS archived_at TIMESTAMPTZ;

-- Add columns to conversation_participants for mute and pin preferences per user
ALTER TABLE conversation_participants ADD COLUMN IF NOT EXISTS muted_until TIMESTAMPTZ;
ALTER TABLE conversation_participants ADD COLUMN IF NOT EXISTS pinned BOOLEAN NOT NULL DEFAULT false;

-- Add columns to messages for editing and soft deletion
ALTER TABLE messages ADD COLUMN IF NOT EXISTS edited_at TIMESTAMPTZ;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ;

-- Create index for searching messages by content
-- We'll use a simple approach: create a trigger to update a search vector
-- For PostgreSQL full-text search, we'll add a content column already exists, create GIN index

-- Index for muted conversations queries
CREATE INDEX IF NOT EXISTS ix_conversation_participants_muted ON conversation_participants (conversation_id, muted_until) WHERE muted_until IS NOT NULL;

-- Index for pinned conversations
CREATE INDEX IF NOT EXISTS ix_conversation_participants_pinned ON conversation_participants (conversation_id, pinned) WHERE pinned = true;

-- Index for deleted messages queries
CREATE INDEX IF NOT EXISTS ix_messages_deleted ON messages (conversation_id, deleted_at) WHERE deleted_at IS NOT NULL;

-- Index for archived conversations
CREATE INDEX IF NOT EXISTS ix_conversations_archived ON conversations (archived_at) WHERE archived_at IS NOT NULL;

-- Index for pinned conversations
CREATE INDEX IF NOT EXISTS ix_conversations_pinned ON conversations (pinned_at) WHERE pinned_at IS NOT NULL;


comment on column conversations.pinned_at is 'Timestamp when conversation was pinned (per-user view)';
comment on column conversations.archived_at is 'Timestamp when conversation was archived (per-user view)';
comment on column conversation_participants.muted_until is 'When the mute expires for this user in this conversation; null means permanently muted';
comment on column conversation_participants.pinned is 'Whether this user has pinned this conversation';
comment on column messages.edited_at is 'Timestamp when the message was last edited; null if never edited';
comment on column messages.deleted_at is 'Timestamp when the message was soft-deleted; null if not deleted';