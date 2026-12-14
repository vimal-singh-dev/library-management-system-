# LibraryOS v1.0 — Deployment Guide

> Specification Baseline: v1.0.0 Frozen (Sections 1–36)  
> Last Updated: 2026-12-14  

---

## 1. Local Development Deployment (Verified with Docker Compose)

### Prerequisites
- Docker Engine / Docker Desktop with Compose v2
- Ports available locally: `80` (Nginx gateway + `/ws` WebSocket proxy), `3000` (Next.js UI), `8080` (Spring Boot API + Swagger `/swagger-ui`), `5432` (PostgreSQL), `6379` (Redis), `8025` (Mailpit UI), `9000` (SeaweedFS S3), `9090` (Prometheus), `3001` (Grafana).

### Startup Command
```bash
cp .env.example .env
docker compose up -d --build
```

### Health & Service Verification
- Application UI (via Nginx): `http://localhost/` (or direct `http://localhost:3000/`)
- Backend Health & Probes: `http://localhost:8080/actuator/health`
- OpenAPI / Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- WebSocket Endpoint (STOMP): `ws://localhost/ws` (upgraded through `infrastructure/nginx/nginx.conf`)
- Dev Demo Credentials (active only when `SEED_DEMO_DATA=true`):
  - Super Admin: `superadmin@libraryos.local` / `LibraryOS@2026!`
  - Library Admin: `admin@libraryos.local` / `LibraryOS@2026!`
  - Librarian: `librarian@libraryos.local` / `LibraryOS@2026!`
  - Student: `student@libraryos.local` / `LibraryOS@2026!` (Pre-seeded with Seat `A01`, QR Card `SEATQR-DEMO-A01-AARAV`, active check-in)

---

## 2. Production Deployment Architecture (`docker-compose.prod.yml` — Pending Staging/Prod Credentials)

> **Status**: Configuration implemented & containerized; **production deployment is pending** external TLS certificates, DNS, and production secrets.

1. Configure `.env` with strong secrets (`POSTGRES_PASSWORD`, `JWT_SECRET`, `MFA_ENCRYPTION_KEY`, `WEBHOOK_SECRET`, `MINIO_ROOT_PASSWORD`, `GRAFANA_ADMIN_PASSWORD`) and explicitly set `SEED_DEMO_DATA=false` and `COOKIE_SECURE=true`.
2. Mount TLS certificates at `infrastructure/nginx/certs/fullchain.pem` and `privkey.pem` for `infrastructure/nginx/nginx.prod.conf` (enforces TLS 1.2/1.3, HSTS, strict CSP with `connect-src 'self' ws: wss:`, and WebSocket `/ws` upgrade headers).
3. Launch with:
   ```bash
   docker compose -f docker-compose.prod.yml up -d --build
   ```
4. Backups & Restoration:
   - Automated backup script: `scripts/backup/backup-db.sh` (AES-256 encrypted `pg_dump` dumps)
   - Verification drill script: `scripts/restore/restore-verify.sh`
5. Internal ports (`5432` PostgreSQL, `6379` Redis, `9090` Prometheus) are **not** publicly mapped in `docker-compose.prod.yml`.
