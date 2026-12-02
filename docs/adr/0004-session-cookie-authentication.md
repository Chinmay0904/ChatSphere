# ADR 0004 — Session-cookie authentication instead of JWTs

- **Status:** Accepted (Phase 2)
- **Supersedes:** the JWT access/refresh design frozen in the Phase 1 documents

## Context

Phase 1 contracts described a 15-minute JWT access token in memory plus a rotating refresh token
cookie. Phase 2 only needs a single web client on the same origin, and the brief requires that no
token be stored in `localStorage` and that logout be secure.

## Decision

Use a server-side HTTP session:

- Session id in `CHATSPHERE_SESSION` (`HttpOnly`, `SameSite=Lax`, `Secure` in prod, 30-minute idle
  timeout), stored by Spring Security's `HttpSessionSecurityContextRepository`.
- The session id is rotated on login (`changeSessionId`) to prevent fixation.
- CSRF uses `CookieCsrfTokenRepository.withHttpOnlyFalse()` with the plain
  `CsrfTokenRequestAttributeHandler`: the `XSRF-TOKEN` cookie, the `/auth/csrf` response and the
  `X-XSRF-TOKEN` header carry the same raw token. No custom SPA handler is needed.
- Logout invalidates the session and clears the cookie.
- Remember-me is **not** supported; the only lifetime is the server-side idle timeout.

## Consequences

- No token parsing/filtering, no refresh rotation or reuse-detection table; less code and fewer
  failure modes.
- Horizontal scaling requires sticky sessions or a shared session store (Redis) — acceptable for
  the current single-instance deployment and a known follow-up.
- Cross-origin deployments must allow credentials and use `SameSite=None; Secure`; the dev setup
  is same-origin through the Vite proxy.
- ADR 0003 (Kafka off the hot path) and the rest of the Phase 1 architecture are unchanged.
