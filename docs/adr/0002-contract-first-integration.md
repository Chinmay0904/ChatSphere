# ADR 0002 — Contract-first integration

**Status:** Accepted · binding for all parallel implementation work
**Date:** 2026-12-01
**Deciders:** Architecture / project owner

## Context

Frontend and backend are implemented by separate agents in parallel. Without a shared contract, each side invents field names, error shapes, and pagination rules, and integration fails late. Phase 1 already froze the REST and STOMP shapes in `docs/api-documentation.md` and the schema in `docs/database-schema.md`; the frontend uses TanStack Query, Zustand, and a typed `src/lib/api/client.ts`, while the backend uses Spring MVC, Bean Validation, and JPA. Any drift between DTOs, migration, and generated types would be invisible until runtime.

## Decision

Freeze the **OpenAPI-equivalent REST contract and the STOMP destination/payload contract before parallel implementation begins**:

- `docs/api-documentation.md` is the source of truth for paths, payloads, status codes, and the RFC 7807 `ProblemDetail` (`traceId`, `errors[]`). Status legend: ✅ implemented, 🟡 frozen for a later phase.
- The frontend API client and TypeScript domain types mirror those shapes; no ad-hoc fields are added on either side without updating the doc first.
- The schema doc is the source of truth for columns; `spring.jpa.hibernate.ddl-auto=validate` + `flyway.validate-on-migrate=true` fail startup on entity/migration drift. Applied migrations are never edited; new changes are new `V<n>` files.
- A typed client (`src/lib/api/client.ts`) parses `ProblemDetail` into `ApiError` (`status`, `title`, `detail`, `fieldErrors`, `traceId`) so forms and error states are contract-driven.
- Contract-level tests assert status codes, error shapes, pagination envelope (`items`, `nextCursor`, `hasMore`), message DTO, and STOMP destinations; CI runs before a phase is accepted.

## Alternatives considered

1. **Code-first OpenAPI generated after backend implementation.** Rejected: frontend would block until backend code exists, defeating parallel work; generated names could churn weekly.
2. **Hand-written types on each side with integration testing at the end.** Rejected: drift is found late and is expensive to trace across agents.
3. **Share compiled DTO artifacts between frontend and backend.** Rejected: couples a TypeScript/Vite build to a Java/Maven artifact and adds tooling for little benefit.
4. **Implement backend first, then UI.** Rejected: delays user-visible validation of flows and the portfolio deliverable.

## Consequences

**Positive**

- Agents work simultaneously against one stable vocabulary (`MessageResponse`, `SendMessageRequest`, `AuthResponse`, cursor envelope).
- Reviewers can compare docs, DTOs, and generated client types line by line.
- Runtime failures surface as typed `ApiError`s and field-level form errors instead of `undefined` fields.
- Schema drift fails fast at boot rather than in production.

**Negative**

- Contract changes require a deliberate doc update and a coordinated agent sync; this feels slower than changing a DTO inline.
- Generated/typed client files must be committed or regenerated deterministically or they will drift from the doc.
- The doc must be precise about phase status, or a frozen 🟡 endpoint may be mistaken for implemented functionality.
- `ddl-auto=validate` catches column drift but not semantic drift (for example, a changed enum meaning).

## Revisit when

- A contract change is needed more than once in a phase, indicating the freeze is too coarse.
- A new transport (SSE, WebRTC) or a second client platform requires a shared schema registry.
- Generated client tooling becomes a build bottleneck or produces unstable output.
- A production incident is traced to contract drift that existing CI checks did not catch.
