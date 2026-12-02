-- V1__init_core_schema.sql
CREATE TABLE users (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username        VARCHAR(32)  NOT NULL,
    email           VARCHAR(255) NOT NULL,
    password_hash   VARCHAR(255) NOT NULL,
    display_name    VARCHAR(80)  NOT NULL,
    avatar_url      TEXT,
    bio             VARCHAR(280),
    role            VARCHAR(20)  NOT NULL DEFAULT 'USER'   CHECK (role   IN ('USER', 'ADMIN')),
    status          VARCHAR(20)  NOT NULL DEFAULT 'OFFLINE' CHECK (status IN ('ONLINE', 'AWAY', 'OFFLINE')),
    last_seen_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Case-insensitive uniqueness without requiring the citext extension.
CREATE UNIQUE INDEX ux_users_email_lower    ON users (LOWER(email));
CREATE UNIQUE INDEX ux_users_username_lower ON users (LOWER(username));

CREATE TABLE conversations (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    type            VARCHAR(16)  NOT NULL CHECK (type IN ('DIRECT', 'GROUP')),
    title           VARCHAR(120),
    description     VARCHAR(500),
    avatar_url      TEXT,
    -- Canonical key for DIRECT conversations: "<lower-uuid>:<higher-uuid>".
    -- Prevents duplicate 1:1 threads at the database level.
    direct_key      VARCHAR(73),
    created_by      UUID REFERENCES users(id) ON DELETE SET NULL,
    last_message_at TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_conversations_direct_key
        CHECK ((type = 'DIRECT' AND direct_key IS NOT NULL)
            OR (type = 'GROUP'  AND direct_key IS NULL)),
    CONSTRAINT chk_conversations_group_title
        CHECK (type <> 'GROUP' OR title IS NOT NULL)
);

CREATE UNIQUE INDEX ux_conversations_direct_key
    ON conversations (direct_key) WHERE direct_key IS NOT NULL;
CREATE INDEX ix_conversations_last_message_at
    ON conversations (last_message_at DESC NULLS LAST);

CREATE TABLE conversation_participants (
    conversation_id UUID NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    user_id         UUID NOT NULL REFERENCES users(id)         ON DELETE CASCADE,
    role            VARCHAR(16) NOT NULL DEFAULT 'MEMBER' CHECK (role IN ('OWNER', 'ADMIN', 'MEMBER')),
    joined_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_read_at    TIMESTAMPTZ,
    muted_until     TIMESTAMPTZ,
    PRIMARY KEY (conversation_id, user_id)
);

CREATE INDEX ix_participants_user ON conversation_participants (user_id);

CREATE TABLE messages (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id     UUID NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    sender_id           UUID REFERENCES users(id) ON DELETE SET NULL,
    -- Client-generated idempotency key: retries of the same send must not duplicate.
    client_message_id   UUID,
    type                VARCHAR(16) NOT NULL DEFAULT 'TEXT'
                            CHECK (type IN ('TEXT', 'IMAGE', 'FILE', 'SYSTEM')),
    content             TEXT,
    attachment_url      TEXT,
    attachment_name     VARCHAR(255),
    attachment_mime     VARCHAR(127),
    attachment_size_bytes BIGINT,
    reply_to_message_id UUID REFERENCES messages(id) ON DELETE SET NULL,
    edited_at           TIMESTAMPTZ,
    deleted_at          TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_messages_payload
        CHECK (deleted_at IS NOT NULL OR type = 'SYSTEM' OR content IS NOT NULL OR attachment_url IS NOT NULL),
    CONSTRAINT chk_messages_attachment_size
        CHECK (attachment_size_bytes IS NULL OR attachment_size_bytes > 0)
);

-- Cursor pagination: (created_at, id) descending per conversation.
CREATE INDEX ix_messages_conversation_created
    ON messages (conversation_id, created_at DESC, id DESC);
CREATE INDEX ix_messages_sender ON messages (sender_id);
CREATE UNIQUE INDEX ux_messages_client_id
    ON messages (sender_id, client_message_id) WHERE client_message_id IS NOT NULL;

CREATE TABLE message_receipts (
    message_id  UUID NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    user_id     UUID NOT NULL REFERENCES users(id)     ON DELETE CASCADE,
    delivered_at TIMESTAMPTZ,
    read_at      TIMESTAMPTZ,
    PRIMARY KEY (message_id, user_id)
);

CREATE INDEX ix_receipts_user_unread ON message_receipts (user_id) WHERE read_at IS NULL;

-- Keep updated_at correct even for raw SQL updates.
CREATE OR REPLACE FUNCTION set_updated_at() RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = now();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_users_updated_at
    BEFORE UPDATE ON users FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_conversations_updated_at
    BEFORE UPDATE ON conversations FOR EACH ROW EXECUTE FUNCTION set_updated_at();
