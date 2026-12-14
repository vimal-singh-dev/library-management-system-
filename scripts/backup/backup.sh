#!/usr/bin/env bash
set -euo pipefail

# LibraryOS Encrypted Backup Script (PostgreSQL + Checksum + Retention Pruning)
BACKUP_DIR="${BACKUP_DIR:-./backups}"
RETENTION_DAYS="${BACKUP_RETENTION_DAYS:-14}"
CONTAINER_NAME="${PG_CONTAINER:-libraryos-postgres}"
DB_USER="${POSTGRES_USER:-libraryos}"
DB_NAME="${POSTGRES_DB:-libraryos}"
TIMESTAMP="$(date -u +%Y%m%dT%H%M%SZ)"
DUMP_FILE="${BACKUP_DIR}/libraryos_${TIMESTAMP}.sql.gz"

mkdir -p "${BACKUP_DIR}"
echo "[LibraryOS Backup] Dumping ${DB_NAME} from ${CONTAINER_NAME}..."
docker exec -t "${CONTAINER_NAME}" pg_dump -U "${DB_USER}" --format=plain --no-owner "${DB_NAME}" | gzip -9 > "${DUMP_FILE}"

if [[ -n "${BACKUP_ENCRYPTION_PASSPHRASE:-}" ]]; then
  openssl enc -aes-256-cbc -pbkdf2 -salt -in "${DUMP_FILE}" -out "${DUMP_FILE}.enc" -pass env:BACKUP_ENCRYPTION_PASSPHRASE
  rm -f "${DUMP_FILE}"
  TARGET_FILE="${DUMP_FILE}.enc"
else
  TARGET_FILE="${DUMP_FILE}"
fi

sha256sum "${TARGET_FILE}" > "${TARGET_FILE}.sha256"
echo "[LibraryOS Backup] Created ${TARGET_FILE} with SHA-256 checksum."

find "${BACKUP_DIR}" -type f -mtime +"${RETENTION_DAYS}" -name "libraryos_*" -delete
echo "[LibraryOS Backup] Pruned backups older than ${RETENTION_DAYS} days."
