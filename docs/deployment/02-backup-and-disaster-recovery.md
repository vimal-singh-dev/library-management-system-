# LibraryOS — Backup & Disaster Recovery Guide

## 1. Recovery Objectives
- **Recovery Point Objective (RPO)**: `15 minutes` (when PostgreSQL continuous WAL archiving is enabled in managed DB / barman; `24h` for daily `pg_dump` cron).
- **Recovery Time Objective (RTO)**: `2 hours` for full server + database + MinIO restoration.

## 2. Automated Database Backup (`scripts/backup/backup.sh`)
- Executes `pg_dump` compressed with `gzip -9`.
- Optionally encrypts using `AES-256-CBC` (`PBKDF2`) when `BACKUP_ENCRYPTION_PASSPHRASE` is set.
- Generates a `.sha256` integrity checksum and prunes archives older than `BACKUP_RETENTION_DAYS` (default `14`).
- Recommended cron schedule (daily 02:00 UTC + off-site `rclone`/`aws s3 cp` sync):
  ```cron
  0 2 * * * cd /opt/libraryos && BACKUP_ENCRYPTION_PASSPHRASE=... ./scripts/backup/backup.sh >> /var/log/libraryos-backup.log 2>&1
  ```

## 3. Automated Restore Verification Drill (`scripts/restore/restore-verify.sh`)
> A backup is **not** considered valid until restoration has been verified.

```bash
./scripts/restore/restore-verify.sh ./backups/libraryos_20261214T020000Z.sql.gz.enc
```
The script:
1. Verifies the `.sha256` checksum.
2. Decrypts & decompresses into an isolated temporary SQL stream.
3. Restores into a scratch database `libraryos_restore_drill`, queries `book_titles`, and drops the scratch DB.

## 4. Object Storage (MinIO) Backup
- Enable MinIO bucket versioning (`mc version enable local/libraryos-assets`) and mirror nightly (`mc mirror`) to an off-site encrypted S3 bucket.
