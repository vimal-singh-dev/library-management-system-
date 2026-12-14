# LibraryOS — STRIDE Threat Model & Security Engineering

## 1. System Trust Boundaries
1. **Untrusted Public Internet -> Nginx Reverse Proxy**: Terminates TLS, applies CSP/HSTS/X-Frame-Options, enforces request body limits and perimeter rate limiting.
2. **Nginx -> Next.js Frontend & Spring Boot API**: Authenticated via `HttpOnly` JWT + Rotating Refresh Cookie + `X-XSRF-TOKEN` CSRF double-submit header.
3. **Spring Boot API -> PostgreSQL / Redis / MinIO**: Parameterized JPA/SQL, private Docker network (not exposed externally in production), short-lived S3 presigned URLs.

## 2. STRIDE Threat Analysis & Mitigations

| Category | Threat Example | Mitigation Implemented in LibraryOS |
| --- | --- | --- |
| **Spoofing** | Credential stuffing, JWT forgery, forged payment webhook | Argon2id password hashing, 5-attempt account lockout (`15m`), per-IP auth rate limiting (`RateLimitFilter`), HMAC-SHA256 JWT signing, optional TOTP MFA, HMAC-SHA256 webhook signature verification |
| **Tampering** | CSRF state mutation, fine amount tampering, copy state corruption | `CookieCsrfTokenRepository` (`X-XSRF-TOKEN`), DTO validation (`@Valid`), server-side `BigDecimal` fine computation, `CopyStateMachine` + `@Version` + `FOR UPDATE` locking |
| **Repudiation** | Disputed book return, fine waiver, or admin role change | Immutable `audit_logs` with `X-Correlation-ID`, `login_history`, `copy_state_history`, `loan_renewals`, `resource_access_logs`, and `payment_webhook_events` |
| **Information Disclosure** | IDOR across members/branches, XSS token theft, malicious file leak | `HttpOnly` cookies (inaccessible to JS), `SecurityUtils.assertInstitutionAccess` & `assertBranchOrAdminAccess`, `accessLevel` checks on digital assets, no JPA entity exposure |
| **Denial of Service** | Search flood, giant file upload, Redis outage | `RateLimitFilter` token buckets, `25MB` upload cap, HikariCP pool bounds, graceful Redis `CacheErrorHandler` fallback |
| **Elevation of Privilege** | Student calling `/api/v1/fines/{id}/waive` or `/api/v1/users` | `@PreAuthorize` method-level permission checks on every endpoint + role provisioning restrictions for `SUPER_ADMIN`/`LIBRARY_ADMIN` |

## 3. File Upload & Path Traversal Defenses
- `DigitalResourceService` inspects raw file magic bytes via **Apache Tika** (`ALLOWED_MIME_TYPES`: PDF, EPUB, TXT, PNG, JPEG), ignoring client-supplied `Content-Type` headers.
- User filenames are sanitized (`Paths.get(...).getFileName()`) and stored under randomized UUID MinIO object keys (`digital/{institutionId}/{uuid}-{safeName}`).

## 4. Indian DPDP Act Alignment Controls
- Explicit data classification and retention schedule (`docs/requirements/02-software-requirements-specification.md`).
- Self-service Personal Data Export (`GET /api/v1/users/me/data-export`) and Erasure Request (`POST /api/v1/users/me/erasure-request`) audited in `dpdp_requests`.
- Financial ledgers remain immutable/anonymized rather than unsafe cascade-deleted.
