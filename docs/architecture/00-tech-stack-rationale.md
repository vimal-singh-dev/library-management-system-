# Technology Stack & Dependency Rationale

| Layer | Technology | Selected Version | Rationale |
| --- | --- | --- | --- |
| **Java Runtime** | Eclipse Temurin Java LTS | `21` (`maven.compiler.release=21`) | Long-Term Support through 2029+, virtual threads ready, records, sealed classes, pattern matching |
| **Backend Framework** | Spring Boot | `3.4.5` | Mature LTS-aligned Spring 6.2 base, Hibernate 6.6, Jakarta EE 10, native RFC 9457 `ProblemDetail`, Micrometer/OTel observability |
| **Security** | Spring Security + JJWT + BouncyCastle/Argon2 | Spring Security `6.4` + `jjwt 0.12.6` + `argon2-jvm` | Industry-standard filter chain, `Argon2PasswordEncoder` (Spring Security Crypto), CSRF, method-level `@PreAuthorize` |
| **Database & Migration** | PostgreSQL + Flyway | PostgreSQL `16-alpine` + Flyway `10.x` | ACID transactions, `FOR UPDATE` locking, native `tsvector` + `pg_trgm` full-text/fuzzy search, deterministic SQL migrations |
| **Cache & Rate Limit** | Redis | `7.4-alpine` | Low-latency search/catalog caching, distributed rate-limit counters (Bucket4j / Redis), session revocation lists |
| **Object Storage** | MinIO (S3-compatible) | `RELEASE.2024-11-07T00-52-20Z` + AWS SDK v2 `2.29.x` | Self-hosted S3 API for covers, digital PDFs, exports, and backups with presigned URLs |
| **Barcodes / QR / PDF / Excel** | ZXing + OpenPDF + Apache POI + OpenCSV | ZXing `3.5.3`, OpenPDF `2.0.3`, POI `5.3.0`, OpenCSV `5.9` | Pure-JVM generation for Code128 barcodes, QR codes, printable labels/receipts, PDF reports, and Excel/CSV import-export |
| **API Docs** | springdoc-openapi | `2.8.4` | Auto-generated OpenAPI 3.1 spec + Swagger UI aligned with Spring Boot 3.4 |
| **Backend Testing** | JUnit 5, Mockito, Testcontainers, REST Assured, PIT | Boot Starter Test + Testcontainers `1.20.4` + PIT `1.17.1` | Real Postgres/Redis/MinIO tests plus mutation testing on fine/circulation invariants |
| **Frontend Framework** | Next.js + React + TypeScript | Next.js `15.2` + React `19` + TS `5.7` | App Router, SSR/CSR hybrid, strong type safety, built-in routing and middleware |
| **UI & Forms** | Tailwind CSS + shadcn/ui + Lucide + Recharts | Tailwind `3.4` + Radix UI primitives + Recharts `2.15` | Accessible headless primitives (WCAG 2.2 AA), clean enterprise styling, theme tokens |
| **Data & Validation** | TanStack Query + React Hook Form + Zod | TanStack Query `5.66` + RHF `7.54` + Zod `3.24` | Optimistic/cached server state, declarative schema validation |
| **Frontend & E2E Testing** | Vitest + RTL + Playwright + axe-core | Vitest `3.0` + Playwright `1.50` + `@axe-core/playwright` | Fast unit/component specs, real browser workflows, automated WCAG audits |
| **Observability** | Actuator + Micrometer + Prometheus + Grafana + OTel | Prometheus `v2.55`, Grafana `11.3`, OTel Java Agent `2.10` | Unified metrics, dashboards, alerting, and trace correlation |
| **Load & Security Tools** | k6, OWASP ZAP, Trivy, Gitleaks | Latest stable container/CLI releases | Scriptable performance, DAST, container/SCA, and secret scanning in CI |
