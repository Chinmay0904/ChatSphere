# ADR 0001 — Modular monolith for the backend

**Status:** Accepted · baseline decision for Phase 1
**Date:** 2026-12-01
**Deciders:** Architecture / project owner

## Context

ChatSphere is built by parallel agents against frozen contracts, with a Phase 1 goal of a bootable, reviewable stack and a v1 scope of one deployment. The domain has clear seams — `auth`, `user`, `conversation`, `message`, `group`, `presence`, `notification`, `websocket`, `event`, plus `config`, `exception`, `common` — but no evidence yet that any single domain needs independent scaling or deployment. Messaging correctness requires `last_message_at` updates and message inserts to share one transaction boundary. Reviewers must be able to boot everything with one command and follow a request end to end.

## Decision

Build **one Spring Boot 3.5 (Java 17) deployable** with modules enforced as Java packages under `com.chatsphere`:

- Each module exposes services or narrowly-scoped query ports; it never exposes repositories or JPA entities to another module.
- Controllers take and return DTO records only; services never leak entities across the HTTP/STOMP boundary.
- Allowed dependencies follow `docs/architecture.md` (for example, `auth → user, common, exception`; `presence → user` ids only; `websocket → all domain modules via services`).
- `conversation` and `message` remain separate modules but share one transaction where needed (`message` insert + `last_message_at` update).
- Cross-module side effects travel as application events → Kafka, not synchronous call chains.
- The STOMP broker is in-memory per node; cross-node delivery is handled by Redis pub/sub, so adding nodes does not require a new service.
- Phase 1 empty modules contain `package-info.java` stating contract and phase.

## Alternatives considered

1. **Microservices per domain** (auth, conversation, messaging, presence as separate deployables). Rejected: distributed transactions for message + `last_message_at`, many moving parts for a single-command demo, and slower agent integration before contracts stabilise.
2. **Serverless functions for REST + managed WebSocket service.** Rejected: cold starts conflict with the latency target and local Compose reproducibility; WebSocket lifecycle control is reduced.
3. **Undifferentiated single package (no module boundaries).** Rejected: removes the seams needed for parallel work and future extraction; reviewers cannot see ownership.

## Consequences

**Positive**

- One command boots the whole stack; one transaction protects messaging invariants.
- Module boundaries are reviewable in code and map directly to the frozen docs.
- No network hop between modules on the message hot path; p95 < 300 ms is achievable.
- Extraction path is explicit: a module already communicates through services/events.

**Negative**

- All modules scale together; a hot presence workload cannot be scaled alone.
- Shared database means a schema change can affect every module; Flyway/`ddl-auto=validate` discipline is mandatory.
- One process is a larger blast radius than isolated services; a bad bean can take down all endpoints.
- Boundary violations are only prevented by review and conventions unless automated checks are added.

## Revisit when

- Sustained load exceeds **10k concurrent WebSocket connections per node** or CPU/memory profiling shows a single module dominating.
- A domain needs an independent release cadence, a separate data store, or isolation from another module's failure.
- Contract tests repeatedly show cross-module coupling that cannot be broken behind a service port.
- The deployment target requires per-service scaling/quotas that Compose cannot express.
