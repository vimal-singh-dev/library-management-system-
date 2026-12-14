# LibraryOS — Software Requirements Specification (SRS)

- **Document ID**: `SRS-LIBRARYOS-001`
- **Version**: `1.0.0`
- **Standard Alignment**: IEEE 830 / ISO/IEC/IEEE 29148

---

## 1. Functional Requirements

### 1.1 Authentication, Identity & Access Control (`FR-AUTH`)
- `FR-AUTH-01`: Users register with email, full name, institutional membership type, and password meeting configurable policy (min 10 chars, upper, lower, digit, special). Passwords hashed with Argon2id.
- `FR-AUTH-02`: Authentication issues short-lived signed JWT (`15m`) and opaque rotating refresh token (`7d`) in `HttpOnly`, `SameSite=Lax` (and `Secure` when HTTPS) cookies. Refresh token reuse revokes the entire token family.
- `FR-AUTH-03`: Email verification via single-use SHA-256 hashed token with expiry (`24h`); password reset via single-use expiring token (`1h`).
- `FR-AUTH-04`: Account lockout after 5 consecutive failed logins for 15 minutes (configurable), recording IP, user-agent, and status in `login_history`. Suspicious login triggers notification event.
- `FR-AUTH-05`: Optional TOTP Multi-Factor Authentication (RFC 6238) with encrypted secret storage and single-use recovery codes.
- `FR-AUTH-06`: Active session list, individual session revocation, and "Logout from all devices" incrementing `token_version` and revoking all refresh tokens.
- `FR-AUTH-07`: Server-side RBAC with 6 system roles and granular permission strings (`CATALOG_READ`, `CATALOG_WRITE`, `CIRCULATION_ISSUE`, `CIRCULATION_RETURN`, `FINE_WAIVE`, `USER_MANAGE`, `AUDIT_READ`, etc.) plus `institution_id` and `branch_id` isolation checks.

### 1.2 Catalog, Inventory & Digital Library (`FR-CAT`, `FR-INV`, `FR-DIG`)
- `FR-CAT-01`: Normalize `book_titles` (bibliographic work), `book_editions` (ISBN-10/13, publisher, pub year, edition, pages, language, cover), and `book_copies` (unique `accession_number`, `barcode`, `qr_code`, `branch_id`, `shelf_id`, `status`, `condition`, `acquisition_cost`).
- `FR-CAT-02`: Full-text search (`to_tsvector('english', ...)`) across title, subtitle, authors, ISBN, category, subject, keywords, publisher with `pg_trgm` fuzzy matching, autocomplete suggestions, recent/popular search telemetry, and related book recommendations.
- `FR-CAT-03`: Bulk CSV/Excel import with two-step preview, row-level validation errors, duplicate detection (ISBN + accession number), and transactional commit.
- `FR-CAT-04`: Generate Code128 barcodes, QR codes, printable label PDFs, catalog CSV/Excel exports, and MARC21 record import/export.
- `FR-INV-01`: Enforce valid copy state transitions among `AVAILABLE`, `RESERVED`, `ISSUED`, `IN_TRANSIT`, `LOST`, `DAMAGED`, `UNDER_REPAIR`, `WITHDRAWN`, logging every transition in `copy_state_history`.
- `FR-INV-02`: Support inter-branch book transfers, stock verification audits (`inventory_audits` + missing detection), suppliers, purchase requests/orders, and donations.
- `FR-DIG-01`: Store PDFs, e-books, papers, and course materials in MinIO/S3 with magic-byte MIME validation, size limits, virus/extension checks, license metadata, access expiration, short-lived signed download/preview URLs, and `resource_access_logs`.

### 1.3 Circulation & Reservations (`FR-CIR`, `FR-RES`)
- `FR-CIR-01`: Book issuance verifies active non-expired membership, borrowing eligibility, active loan count `< max_loans`, unpaid fines `<= max_fine_threshold`, copy state `AVAILABLE` (or `RESERVED` allocated to this member), branch permission, and resource policy. Uses `SELECT ... FOR UPDATE` on `book_copies` and unique partial index on `loans(copy_id) WHERE status IN ('ACTIVE', 'OVERDUE')`.
- `FR-CIR-02`: Due date calculation respects institutional `borrowing_policies`, weekends, and `holidays` / closure calendars; stores UTC `TIMESTAMPTZ` and displays in institutional timezone.
- `FR-CIR-03`: Book return retrieves active loan, updates physical condition, calculates overdue fines (`BigDecimal`), transitions loan to `RETURNED`, and atomically allocates the copy to the next `WAITING` reservation (`ALLOCATED`) or sets copy `AVAILABLE`.
- `FR-CIR-04`: Renewal checks `renewal_count < max_renewals`, unpaid fine threshold, no active reservation queue on the title/branch, and updates `loan_renewals` history.
- `FR-RES-01`: Members reserve titles per branch; FIFO queue with optional faculty priority policy. Scheduled job expires unpicked `ALLOCATED` reservations past `pickup_deadline` and promotes the next waiter.

### 1.4 Fines, Payments & Membership (`FR-FIN`, `FR-MEM`)
- `FR-FIN-01`: Monetary calculations use `BigDecimal` (`NUMERIC(12,2)`, `RoundingMode.HALF_UP`) with default currency `INR`. Overdue fine = `billable_overdue_days * daily_rate` (skipping holidays/grace period), capped at `max_fine_amount`.
- `FR-FIN-02`: Support lost/damaged charges, partial payments, full payments, manager-approved waivers (`FINE_WAIVE` permission), refunds (never exceeding paid total), receipts, and `payment_allocations`.
- `FR-FIN-03`: Payment gateway abstraction (`PaymentGatewayProvider`) with full Sandbox checkout, HMAC-SHA256 webhook signature verification, idempotency keys, and duplicate webhook protection. Real gateways stay disabled unless configured.
- `FR-MEM-01`: Member lifecycle (`PENDING`, `ACTIVE`, `SUSPENDED`, `EXPIRED`, `DEACTIVATED`), digital membership card with signed QR payload, department/course/academic-year tracking, and bulk student CSV import.

### 1.5 Notifications, Analytics & AI (`FR-NTF`, `FR-ANL`, `FR-AI`)
- `FR-NTF-01`: Transactional outbox (`outbox_events`) guarantees atomic emission alongside circulation/fine/reservation commits. Background worker dispatches in-app & SMTP email notifications with template rendering, user preferences, deduplication keys, exponential backoff retries, and dead-letter status.
- `FR-ANL-01`: Real-time metrics (titles, copies, availability, overdue, fines, branch performance, trends, utilization, turnover) with date/branch/department filters and CSV/Excel/PDF exports.
- `FR-AI-01`: Feature-flagged (`LIBRARYOS_AI_ENABLED`) natural language search & catalog-grounded assistant that queries actual PostgreSQL catalog records, cites accession/availability from DB truth only, and falls back deterministically when disabled/unavailable.

---

## 2. Non-Functional Requirements (`NFR`)

| ID | Category | Requirement | Target / Mechanism |
| --- | --- | --- | --- |
| `NFR-PERF-01` | Latency | Read API P95 latency | `< 300 ms` under baseline/load tests |
| `NFR-PERF-02` | Latency | Write API P95 latency | `< 500 ms` (circulation/payments) |
| `NFR-PERF-03` | Latency | Catalog FTS search P95 | `< 1000 ms` on 100k titles / 250k copies |
| `NFR-SEC-01` | Security | OWASP Top 10 protections | Parameterized JPA/SQL, CSP, HSTS, CSRF, Rate limit, RBAC, IDOR checks |
| `NFR-SEC-02` | Security | Secrets & Credentials | Zero secrets in VCS; env injection; Argon2id passwords |
| `NFR-REL-01` | Reliability | Transactional integrity | ACID transactions, `SELECT FOR UPDATE`, `@Version`, idempotency keys |
| `NFR-REL-02` | Recovery | Backup & Restore | RPO `15 min` (with WAL archiving), RTO `2 hours` verified by drill |
| `NFR-ACC-01` | Accessibility | WCAG 2.2 Level AA | Keyboard nav, ARIA, contrast `>= 4.5:1`, `axe-core` clean |
| `NFR-OBS-01` | Observability | Logs, Metrics, Traces | Structured JSON logs with `X-Correlation-ID`, Micrometer/Prometheus, OTel |
| `NFR-PRT-01` | Portability | Twelve-Factor Container | Docker multi-stage non-root builds, stateless backend, env-driven config |

---

## 3. Assumptions, Dependencies & Constraints

- **Assumptions**: Institutions operate one or more branches under a single logical institution hierarchy in the modular monolith; default currency is `INR` and timezone `Asia/Kolkata` (both configurable per institution).
- **Dependencies**: Java 21 LTS, Spring Boot 3.4, PostgreSQL 16, Redis 7, MinIO (S3 API), Node.js 22+ / Next.js 15, Mailpit/SMTP server for email notifications.
- **Constraints**:
  - Real payment processing (Razorpay/Stripe live keys) and cloud provisioning require explicit operator configuration and authorization; local environment uses the Sandbox payment provider and local MinIO/Mailpit.
  - External ISBN metadata lookup (OpenLibrary) gracefully falls back when offline or rate-limited.

---

## 4. Data Classification & Retention Policies (DPDP Act Alignment)

| Data Class | Examples | Storage & Protection | Retention Policy | Deletion / Anonymization |
| --- | --- | --- | --- | --- |
| **Public** | Catalog titles, authors, categories, branch hours | PostgreSQL + public cache | Indefinite while catalog active | Soft-archive (`archived_at`) |
| **Internal** | Inventory audits, purchase orders, system settings | PostgreSQL (branch-scoped RBAC) | 7 years | Archive to cold storage |
| **Confidential (PII)** | Member name, email, phone, address, student/faculty ID, login IP | PostgreSQL + TLS in transit + encryption at rest (host/volume) | Active membership + 3 years post-deactivation | Subject to DPDP data export (`GET /api/v1/users/me/data-export`) & erasure/anonymization request (`POST /api/v1/users/me/erasure-request`) once active loans & unpaid fines = 0 |
| **Restricted (Financial / Auth)** | Password hashes, TOTP secrets, refresh tokens, fine/payment ledgers | Argon2id / AES-GCM encrypted fields; immutable ledger | Financial records: 8 years (statutory accounting); Refresh tokens: 7 days | Financial records are anonymized on PII erasure rather than cascade-deleted to preserve ledger integrity |
