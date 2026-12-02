# ChatSphere — Database Schema (v1)

**Engine:** PostgreSQL 16
**Migrations:** Flyway, `backend/src/main/resources/db/migration` (current: V5)
**Naming:** `snake_case` tables/columns, plural table names, UUID primary keys (`gen_random_uuid()`).

This document is the single source of truth for the schema. The backend entities and Flyway
migration must both match it, and `spring.jpa.hibernate.ddl-auto=validate` fails the build if
they drift.

---

## Entity relationship overview

```
users 1 ────< conversation_participants >──── 1 conversations
  │                                                │
  │ 1                                              │ 1
  └────────< messages >────────────────────────────┘
                │ 1
                └────< message_receipts >──── 1 users

conversations 1 ────< conversation_membership_periods >──── 1 users
```

- A **conversation** is either `DIRECT` (exactly two participants) or `GROUP` (2..n participants).
- A **message** always belongs to a conversation; the sender may be `NULL` for deleted accounts
  (messages are retained and rendered as "Deleted user").
- **Receipts** track per-recipient delivery/read state.
- **Membership periods** are the durable audit trail for group joins, leaves, removals and role
  changes. The active roster is still `conversation_participants`.
- Presence is **not** stored here — it is ephemeral and lives in memory for this single-instance
  phase, behind a `PresenceService` adapter.

---

## Migration V1 — core messaging schema

```sql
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
```

---

## Column-level rules

### users
| Column | Rule |
|---|---|
| `username` | 3–32 chars, `^[a-zA-Z0-9_]+$`, unique case-insensitively |
| `email` | RFC 5322-lite, max 255, unique case-insensitively |
| `password_hash` | BCrypt (`$2a$…`, 60 chars) — never plaintext, never logged |
| `display_name` | 1–80 chars |
| `status` | Mirrors Redis presence for cold reads; source of truth is Redis while online |
| `last_seen_at` | Updated on disconnect (Phase 3) |

### conversations
| Column | Rule |
|---|---|
| `type` | `DIRECT` or `GROUP` |
| `direct_key` | Required for DIRECT, forbidden for GROUP; computed in the service layer as the two user UUIDs sorted lexicographically and joined with `:` |
| `last_message_at` | Denormalised for cheap conversation-list sorting; updated in the same transaction as message insert |

### conversation_participants
| Column | Rule |
|---|---|
| `role` | `OWNER` (exactly one per group), `ADMIN`, `MEMBER` |
| `last_read_at` | Drives unread badges; advanced when a user reads the thread |
| `muted_until` | `NULL` = not muted |

### messages
| Column | Rule |
|---|---|
| `client_message_id` | Client UUID; unique per sender for idempotent retries |
| `content` | Max 4,000 chars for TEXT; required unless attachment/system/deleted |
| `deleted_at` | Soft delete; `content` is nulled by the service, tombstone rendered |
| `reply_to_message_id` | Self-reference, `ON DELETE SET NULL` |

---

## Migration V4 — realtime receipt indexes

Adds `message_receipts (message_id, delivered_at)`, `(message_id, read_at)` and
`messages (conversation_id, sender_id, sequence_number)` indexes used by receipt summaries and
bulk acknowledgement.

## Migration V5 — group membership history and recipient counts

Adds `conversation_membership_periods` (`joined_at`, `left_at`, `joined_sequence`,
`left_sequence`, `removed_by`, `removal_reason`) with conversation/user/role indexes, plus
`messages.recipient_count` fixed at send time. Existing participants are backfilled with an open
period.

```sql
CREATE TABLE conversation_membership_periods (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id UUID NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role VARCHAR(16) NOT NULL CHECK (role IN ('OWNER', 'ADMIN', 'MEMBER')),
    joined_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    left_at TIMESTAMPTZ,
    joined_sequence BIGINT NOT NULL DEFAULT 0,
    left_sequence BIGINT,
    removed_by UUID REFERENCES users(id) ON DELETE SET NULL,
    removal_reason VARCHAR(32) CHECK (removal_reason IN ('LEFT', 'REMOVED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
```

## Index rationale

| Index | Serves |
|---|---|
| `ux_users_email_lower`, `ux_users_username_lower` | Login / registration uniqueness, case-insensitive |
| `ux_conversations_direct_key` | Prevents duplicate 1:1 threads under concurrency |
| `ix_conversations_last_message_at` | "Sort my chats by recent activity" |
| `ix_participants_user` | "List every conversation for user X" |
| `ix_messages_conversation_created` | Reverse-chronological history + keyset pagination |
| `ux_messages_client_id` | Exactly-once send retries |
| `ix_receipts_user_unread` | Unread counts per user |
| `ix_receipts_message_delivered`, `ix_receipts_message_read` | Sender receipt summaries and status |
| `ix_membership_conversation_user` | Group member and history reads |
| `ix_membership_open` | Locating the open period when a member leaves |
| `ix_participants_conversation_role` | Admin counts and last-admin checks |

---

## Flyway conventions

- File naming: `V<number>__<snake_case_description>.sql`; never edit an applied migration.
- One logical change per migration, small and reversible by design (forward-only).
- Applied migrations are verified on every boot; `flyway.validate-on-migrate=true`.
- Phase 5 is `V5__group_membership_history.sql`; the next migration must be `V6__...`.
- Demo seed data is **not** a migration. It lives in `backend/src/main/resources/db/seed/` and is
  loaded explicitly by developers (documented in the README), so production never receives it.
