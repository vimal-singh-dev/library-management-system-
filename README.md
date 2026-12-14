# LibraryOS — Enterprise Library Management System

**LibraryOS** is a production-oriented, multi-branch, multi-institution Library Management System engineered as a **Java 21 + Spring Boot 3.4 modular monolith** paired with a **Next.js (TypeScript) + Tailwind CSS + shadcn/ui** web application, backed by **PostgreSQL 16**, **Redis 7**, and **MinIO (S3-compatible)** storage.

## Key Capabilities

- **Identity & RBAC**: Argon2id password hashing, HttpOnly cookie JWT + rotating refresh tokens, CSRF protection, optional TOTP MFA, account lockout, session management, login history, and 6 granular roles (`SUPER_ADMIN`, `LIBRARY_ADMIN`, `LIBRARIAN`, `FACULTY`, `STUDENT`, `GUEST`) with branch-level isolation.
- **Bibliographic Catalog & Inventory**: Normalized Titles, Editions, and Physical Copies (unique accession numbers, barcodes, QR codes), 8-state copy lifecycle with transition validation, CSV/Excel bulk import/export with preview, MARC21 export/import, stock audits, suppliers, purchase orders, and inter-branch transfers.
- **Circulation & Reservations**: Concurrency-safe book issuing/returning/renewals (`SELECT FOR UPDATE` + partial unique loan index + optimistic `@Version`), weekend/holiday-aware due dates, FIFO reservation queues with configurable priority and expiry allocation.
- **Fines, Payments & Digital Library**: Precise `BigDecimal` INR monetary engine, holiday-aware daily fines with configurable caps, partial/full payments, waivers with approval, refunds, Sandbox Payment Gateway with HMAC-SHA256 webhook verification & idempotency, and MinIO-backed digital library with magic-byte validation and short-lived signed URLs.
- **Notifications, Analytics & Feature-Flagged AI**: Transactional Outbox notifications (in-app + email), branch/collection analytics with CSV/Excel/PDF exports, and optional catalog-grounded AI assistant behind feature flags with deterministic fallback.

## Quick Start (Local Development via Docker Compose)

```bash
cp .env.example .env
docker compose up --build
```

Services started by `docker compose`:
- **Frontend (Next.js)**: `http://localhost:3000`
- **Backend API (Spring Boot)**: `http://localhost:8080`
- **Swagger UI / OpenAPI**: `http://localhost:8080/swagger-ui.html`
- **Nginx Reverse Proxy**: `http://localhost:80`
- **Mailpit (Dev Email UI)**: `http://localhost:8025`
- **SeaweedFS S3 Endpoint / Master Status**: `http://localhost:9000` / `http://localhost:9333/cluster/status` (S3-compatible object storage replacing deprecated `minio/minio` community tags)
- **Prometheus**: `http://localhost:9090`
- **Grafana**: `http://localhost:3001`

> **Note**: Demo credentials are seeded **only** when `SPRING_PROFILES_ACTIVE=dev` (or `LIBRARYOS_SEED_DEMO=true`) and are documented in [docs/deployment/environment-configuration.md](docs/deployment/environment-configuration.md). Never enable demo credentials in production.

## Repository Layout

```text
library-os/
  frontend/        # Next.js 15 + TypeScript + Tailwind + shadcn/ui + PWA
  backend/         # Java 21 + Spring Boot 3.4 Modular Monolith + Flyway
  infrastructure/  # Docker, Nginx, Prometheus, Grafana, OTel, Deployment configs
  tests/           # Playwright E2E, k6 performance, security scan configs
  scripts/         # Setup, backup, restore, and deployment automation
  docs/            # PRD, SRS, Architecture, ADRs, ERD, Manuals, Reports
  .github/         # CI/CD workflows
```

## Documentation Index

- [Project Status](PROJECT_STATUS.md) & [Tasks](TASKS.md)
- [Product Requirements Document](docs/requirements/01-product-requirements-document.md)
- [Software Requirements Specification](docs/requirements/02-software-requirements-specification.md)
- [System Architecture](docs/architecture/01-system-architecture.md)
- [Database ER Diagram](docs/architecture/02-database-er-diagram.md)
- [UI Design System](docs/design/01-ui-design-system.md)
- [Security Policy](SECURITY.md)

## License

Licensed under the [MIT License](LICENSE).
