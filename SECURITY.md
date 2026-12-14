# Security Policy — LibraryOS

## Supported Versions
| Version | Supported |
| --- | --- |
| `1.x` (`main`) | Yes |

## Security Architecture Highlights
- **Authentication**: Argon2id password hashing, short-lived JWT in `HttpOnly` cookies, rotating refresh tokens, CSRF protection, configurable password policies, TOTP MFA, and account lockout.
- **Authorization**: Method-level RBAC (`@PreAuthorize`) + strict institution/branch scoping in service boundaries.
- **Database & Uploads**: Parameterized queries, Flyway migrations, magic-byte file verification, randomized object storage keys, and signed URLs.
- **Data Privacy**: Aligned with Indian DPDP Act principles (data minimization, retention policies, export & anonymization workflows).

## Reporting a Vulnerability
Do **not** open public GitHub issues for security vulnerabilities. Report privately to the security maintainers with:
1. Affected component/endpoint and reproduction steps.
2. Impact assessment (confidentiality, integrity, availability).
3. Proof-of-concept payload (sanitized).

Never commit real credentials, TLS private keys, or personal data to this repository.
