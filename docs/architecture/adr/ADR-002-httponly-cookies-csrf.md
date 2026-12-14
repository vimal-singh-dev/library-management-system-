# ADR-002: HttpOnly Cookie Authentication with Refresh Token Rotation & CSRF

- **Status**: Accepted
- **Date**: 2026-12-14

## Context
Storing JWTs in `localStorage` or `sessionStorage` exposes tokens to XSS exfiltration.

## Decision
Issue short-lived JWT access tokens (`15m`) and opaque rotating refresh tokens (`7d`) via `HttpOnly`, `SameSite=Lax` (`Secure` in HTTPS) cookies. Store SHA-256 hashes of refresh tokens in PostgreSQL (`refresh_tokens` with `family_id` and `replaced_by_id`) so any reuse of a rotated token revokes the entire token family. Enable Spring Security CSRF protection using `XSRF-TOKEN` cookie + `X-XSRF-TOKEN` header for browser state-changing calls, while validating `Authorization: Bearer` only for non-browser API clients when explicitly configured.

## Consequences
- **Pros**: Immune to XSS token theft; detects refresh token replay; supports instant "logout all devices" via user `token_version`.
- **Cons**: Requires credentialed CORS (`allowCredentials=true`) and CSRF token header on frontend mutating requests.
