# LibraryOS v1.0 — Security Assessment Report

> Specification Baseline: v1.0.0 Frozen (Sections 1–36)  
> Last Updated: 2026-12-14  
> Methodology: STRIDE Threat Modeling (`docs/security/01-stride-threat-model.md`) + Static Control Audit

---

## 1. Security Architecture & Controls Implemented

| Control Area | Implementation | Scope / Verification |
| --- | --- | --- |
| Password Hashing | Argon2id (`Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8`) | Verified via `AuthServiceUnitTest` |
| Browser Session & CSRF | `HttpOnly` JWT access/refresh cookies with refresh-token rotation + `CookieCsrfTokenRepository` (`X-XSRF-TOKEN`) | Verified via `AuthSecurityUnitTest` |
| Multi-Factor Auth & Lockout | TOTP (`dev.samstevens.totp`), login throttling, `token_version` global revocation | Implemented in `iam` |
| RBAC & Tenant/Branch Isolation | `@EnableMethodSecurity` + granular authorities (`PERM_FLOOR_PLAN_DESIGN`, `PERM_SEAT_MANAGE`, `PERM_ATTENDANCE_MANAGE`, `PERM_MEMBERSHIP_BILLING`) + `SecurityUtils.assertInstitutionAccess` / `assertBranchOrAdminAccess` | Verified via unit tests (`FloorPlanServiceUnitTest`, `CirculationServiceUnitTest`) |
| Payment Webhook Security | `SandboxPaymentGatewayProvider` HMAC-SHA256 verification + `PaymentWebhookEvent` dedup table | Verified via `SandboxPaymentGatewayProviderTest`, `StudyBillingAndCardUnitTest` |
| Membership Card QR Privacy | Opaque revocable tokens (`SEATQR-...`), zero member PII encoded in QR, real-time server verification + `card_revocations` | Verified via `StudyBillingAndCardUnitTest` |
| Member Floor Plan Privacy | `FloorPlanService.getLiveDashboard(..., sanitizeForMember = true)` strips `assignedMemberId`, `memberName`, `memberPhone`, `memberEmail`, and billing balances on `/api/v1/seats/availability` | Verified via `FloorPlanServiceUnitTest.memberSafeDashboardStripsAllOtherMemberPii` |
| WebSocket Channel Security | `WebSocketConfig.StompAuthChannelInterceptor` enforces JWT auth on `CONNECT` and institution/branch authorization on `SUBSCRIBE /topic/branches/{branchId}/seating`; `SeatingRealtimePublisher` omits PII | Implemented in `com.libraryos.seating.realtime` |
| File Upload Validation | Apache Tika magic-byte MIME validation (`DigitalResourceService`), S3 object keys, short-lived signed URLs | Verified via `BarcodeAndDigitalSecurityTest` |
| Security Headers & Proxy | `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy`, CSP (`default-src 'self'`), rate limiting in Nginx & Spring filter | Configured in `SecurityConfig.java`, `nginx.conf`, `nginx.prod.conf` |

---

## 2. Automated Security Scans & Known Gaps

| Scan Type | Tool Configured | Execution Status in Local Environment |
| --- | --- | --- |
| Unit Security Assertions | JUnit 5 + Mockito | **Executed & Passed** (`AuthSecurityUnitTest`, `BarcodeAndDigitalSecurityTest`, `StudyBillingAndCardUnitTest`) |
| Secret Audit (Source Tree) | Repo inspection / CI Gitleaks workflow | No committed production secrets; `.env.example` holds placeholder dev tokens only; `DemoDataSeeder` & `SeatingDemoSeeder` are gated by `libraryos.features.seed-demo-data` |
| DAST Scan (OWASP ZAP) | `.github/workflows/ci-cd.yml` | **Not executed locally** (runs in CI pipeline against ephemeral staging) |
| SCA / Container Scan (Trivy) | `.github/workflows/ci-cd.yml` | **Not executed locally** (runs in CI pipeline upon push to `main`) |

---

## 3. Compliance Note
DPDP Act data export/retention endpoints and audit logs (`audit_logs`) are implemented; however, formal third-party penetration testing and legal compliance certification are **not claimed** and remain pending formal staging audits.
