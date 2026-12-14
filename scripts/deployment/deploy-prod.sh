#!/usr/bin/env bash
set -euo pipefail

# Production Deployment Script with Pre-Flight Backup & Rollback Support
echo "[LibraryOS Deploy] Running pre-deployment backup..."
./scripts/backup/backup.sh

echo "[LibraryOS Deploy] Pulling/building production containers..."
docker compose -f docker-compose.prod.yml build
docker compose -f docker-compose.prod.yml up -d

echo "[LibraryOS Deploy] Waiting for backend readiness probe..."
for i in $(seq 1 30); do
  if curl -fsS http://localhost/actuator/health/readiness >/dev/null 2>&1; then
    echo "[LibraryOS Deploy] Backend is READY."
    exit 0
  fi
  sleep 3
done

echo "[LibraryOS Deploy] Readiness check failed! Inspecting logs..." >&2
docker compose -f docker-compose.prod.yml logs --tail=50 backend >&2
exit 1
