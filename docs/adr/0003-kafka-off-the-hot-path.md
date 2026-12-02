# ADR 0003 — Kafka off the message hot path

**Status:** Accepted · applies from Phase 3 onward
**Date:** 2026-12-01
**Deciders:** Architecture / project owner

## Context

ChatSphere targets p95 message persist → fan-out **< 300 ms in-region** and must keep working when infrastructure is degraded. The stack includes PostgreSQL 16 (durable store), Redis 7 (presence, typing, rate limits, pub/sub) and Kafka 3.9 KRaft (async events). Message send flow is: STOMP frame → validate → membership re-check → transactional insert + `last_message_at` update → conversation topic fan-out → `message.created` event. Side effects include notifications, analytics, and audit. If Kafka were required before delivery, a slow or unavailable broker would make chat visibly fail even though the database committed.

## Decision

- **PostgreSQL commit is the authoritative acknowledgement.** Return/publish `MessageResponse` only after the transaction commits; emit `message.created`, `conversation.created`, and `user.registered` with an **outbox-style publish-after-commit** producer.
- **Kafka carries side effects only** (notifications, analytics, audit). No browser client consumes Kafka directly.
- **Redis pub/sub relays realtime frames across nodes**; the STOMP broker is in-memory per node. Presence/typing live in Redis TTL keys, never in Kafka.
- Inbound sends are idempotent via `clientMessageId` + `ux_messages_client_id`; a retry returns the original message.
- Consumers must be idempotent because at-least-once delivery can repeat events; ordering is not assumed — clients reconcile using `(created_at, id)` cursors.
- Kafka producer retries use bounded backoff; broker failure is logged and measured, never propagated to the sender as a send failure.

## Alternatives considered

1. **Kafka as the chat log / delivery path** (write to Kafka, persist asynchronously, fan out from consumer). Rejected: adds broker latency and an availability dependency to every send; complicates read-your-writes and idempotent retries.
2. **Synchronous publish before commit.** Rejected: two-phase failure (event published, DB rollback) and slow consumers block the request.
3. **Database polling for fan-out** (clients or workers poll for new rows). Rejected: higher latency, wasted queries, and poor behaviour at 10k connections; polling is acceptable only as a recovery path via REST cursor after a socket drop.
4. **Skip Kafka entirely and do notifications inline.** Rejected: a slow notification path would couple to message latency and lose the event trail required by the architecture.

## Consequences

**Positive**

- Chat latency is bounded by Postgres + in-memory broker + Redis relay, not by Kafka health.
- Kafka outage degrades only notifications/analytics; sends and history still work.
- Event trail supports notifications and future analytics without changing the send contract.
- Idempotency and cursor reconciliation make duplicate/delayed delivery safe.

**Negative**

- Two delivery mechanisms (Redis for realtime, Kafka for events) must be operated and monitored.
- Outbox-style publishing adds a table/async publisher and eventual consistency: a notification can arrive slightly after the message is visible.
- Consumers must handle duplicates, out-of-order events, and replay; this is extra implementation and test work.
- If Redis is unavailable, cross-node fan-out and presence are degraded (local-node delivery only, presence "unknown") even though Kafka is healthy.

## Failure semantics

| Failure | Behaviour |
|---|---|
| PostgreSQL unavailable | Send fails with `503` ProblemDetail; `/health` reports `DEGRADED` |
| Kafka unavailable | Send succeeds; producer retries with bounded backoff; notification lag appears in logs/metrics |
| Redis unavailable | Chat still works; presence degrades to "unknown"; rate limits fall back to in-memory; cross-node relay unavailable |
| Duplicate send | `clientMessageId` uniqueness returns the original message; consumers tolerate repeated events |
| Socket drop | Client reconnects with backoff + jitter and fetches missed messages via REST cursor |

## Revisit when

- Notification or analytics consumers require strict ordering or exactly-once effects that the current at-least-once design cannot express.
- Kafka lag or outbox backlog persistently exceeds the notification SLA.
- Cross-datacentre fan-out is required and Redis pub/sub is no longer sufficient.
- Measured Kafka overhead is proven negligible **and** a single source of truth for delivery would materially simplify the system.
