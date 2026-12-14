#!/usr/bin/env bash
set -euo pipefail

# LibraryOS Automated Backup Verification & Restore Drill
BACKUP_FILE="${1:?Usage: restore-verify.sh <path-to-backup.sql.gz|enc>}"
CONTAINER_NAME="${PG_CONTAINER:-libraryos-postgres}"
DB_USER="${POSTGRES_USER:-libraryos}"
TEST_DB="libraryos_restore_drill"

if [[ -f "${BACKUP_FILE}.sha256" ]]; then
  sha256sum -c "${BACKUP_FILE}.sha256"
fi

TMP_SQL="$(mktemp /tmp/libraryos_restore_XXXXXX.sql)"
trap 'rm -f "${TMP_SQL}"' EXIT

if [[ "${BACKUP_FILE}" == *.enc ]]; then
  : "${BACKUP_ENCRYPTION_PASSPHRASE:?BACKUP_ENCRYPTION_PASSPHRASE is required for encrypted backup}"
  openssl enc -d -aes-256-cbc -pbkdf2 -in "${BACKUP_FILE}" -pass env:BACKUP_ENCRYPTION_PASSPHRASE | gunzip -c > "${TMP_SQL}"
else
  gunzip -c "${BACKUP_FILE}" > "${TMP_SQL}"
fi

echo "[LibraryOS Restore Drill] Recreating isolated verification database ${TEST_DB}..."
docker exec -i "${CONTAINER_NAME}" psql -U "${DB_USER}" -d postgres -c "DROP DATABASE IF EXISTS ${TEST_DB};"
docker exec -i "${CONTAINER_NAME}" psql -U "${DB_USER}" -d postgres -c "CREATE DATABASE ${TEST_DB};"
docker exec -i "${CONTAINER_NAME}" psql -U "${DB_USER}" -d "${TEST_DB}" < "${TMP_SQL}"

TITLE_COUNT=$(docker exec -i "${CONTAINER_NAME}" psql -U "${DB_USER}" -d "${TEST_DB}" -tAc "SELECT COUNT(*) FROM book_titles;")
echo "[LibraryOS Restore Drill] Verified restore integrity: book_titles count = ${TITLE_COUNT}"
docker exec -i "${CONTAINER_NAME}" psql -U "${DB_USER}" -d postgres -c "DROP DATABASE IF EXISTS ${TEST_DB};"
