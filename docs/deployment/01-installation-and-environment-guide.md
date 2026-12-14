# LibraryOS — Installation, Environment & Deployment Guide

## 1. Local Development Quick Start (Docker Compose)

Prerequisites: Docker Engine + Docker Compose v2 (or Java 21 + Maven 3.9+ + Node.js 22+ + PostgreSQL 16 + Redis 7 + MinIO for native runs).

```bash
cp .env.example .env
docker compose up --build
```

### Local Service Endpoints
- **Frontend Web App**: `http://localhost:3000`
- **Nginx Reverse Proxy**: `http://localhost:80`
- **Backend API**: `http://localhost:8080`
- **Swagger UI / OpenAPI**: `http://localhost:8080/swagger-ui.html`
- **Mailpit (Dev Email Inbox)**: `http://localhost:8025`
- **MinIO Console**: `http://localhost:9001`
- **Prometheus**: `http://localhost:9090`
- **Grafana**: `http://localhost:3001`

### Development-Only Demo Credentials
Seeded **only** when `SPRING_PROFILES_ACTIVE=dev` and `LIBRARYOS_SEED_DEMO=true` (never enabled in `prod`):

| Role | Email | Password (Dev Only) |
| --- | --- | --- |
| `SUPER_ADMIN` | `superadmin@libraryos.local` | `LibraryOS@2026!` |
| `LIBRARY_ADMIN` | `admin@libraryos.local` | `LibraryOS@2026!` |
| `LIBRARIAN` | `librarian@libraryos.local` | `LibraryOS@2026!` |
| `FACULTY` | `faculty@libraryos.local` | `LibraryOS@2026!` |
| `STUDENT` | `student@libraryos.local` | `LibraryOS@2026!` |
| `STUDENT` (Branch 2) | `student2@libraryos.local` | `LibraryOS@2026!` |

---

## 2. Environment Variables Reference

| Variable | Purpose | Production Requirement |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | Active Spring profile (`dev` or `prod`) | Must be `prod` |
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | PostgreSQL connection credentials | Strong unique password |
| `REDIS_PASSWORD` | Redis auth secret | Mandatory in `docker-compose.prod.yml` |
| `MINIO_ROOT_USER`, `MINIO_ROOT_PASSWORD`, `MINIO_PUBLIC_ENDPOINT` | S3/MinIO object storage access & presigned URL host | HTTPS public endpoint |
| `LIBRARYOS_JWT_SECRET` | HMAC JWT signing secret | >= 64 random bytes |
| `LIBRARYOS_MFA_KEY` | AES-GCM encryption key for TOTP secrets | Exactly 32 bytes |
| `LIBRARYOS_PAYMENT_WEBHOOK_SECRET` | HMAC-SHA256 webhook signature secret | Cryptographic secret |
| `LIBRARYOS_COOKIE_SECURE` | Sets `Secure` attribute on auth cookies | `true` behind HTTPS |
| `LIBRARYOS_CORS_ORIGINS` | Comma-separated allowed browser origins | Exact production domain(s) |
| `LIBRARYOS_SEED_DEMO` | Seeds dev demo accounts & books | Must be `false` |
| `LIBRARYOS_AI_ENABLED` | Enables catalog-grounded AI assistant mode | Optional (`false` by default in prod) |
| `LIBRARYOS_PAYMENT_LIVE_ENABLED` | Enables live gateway adapter | `false` until merchant approval |

---

## 3. Production Deployment Options

### Option A: Single-Server Docker Deployment (Recommended Default)
1. Provision an Ubuntu 24.04 LTS VM (4 vCPU, 8 GB RAM, encrypted SSD) behind a firewall allowing only `22`, `80`, `443`.
2. Place TLS certificates (`fullchain.pem`, `privkey.pem`) in `infrastructure/nginx/certs/`.
3. Populate `.env` with `SPRING_PROFILES_ACTIVE=prod`, `LIBRARYOS_SEED_DEMO=false`, `LIBRARYOS_COOKIE_SECURE=true`, and rotated 64-byte secrets.
4. Run:
   ```bash
   ./scripts/deployment/deploy-prod.sh
   ```
5. Database migrations (`Flyway`) execute automatically on backend startup before readiness passes.

### Option B: Managed Database & Cloud Scaling
- Point `SPRING_DATASOURCE_URL` to Managed PostgreSQL (RDS/Cloud SQL with automated PITR WAL archiving) and `MINIO_ENDPOINT` to AWS S3 / GCS S3-interop.
- Scale stateless `backend` and `frontend` replicas behind a cloud load balancer or Kubernetes Deployment (HPA on CPU/latency) using Redis for shared cache.
