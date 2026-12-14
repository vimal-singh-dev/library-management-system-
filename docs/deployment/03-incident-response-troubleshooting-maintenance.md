# LibraryOS — Incident Response, Troubleshooting & Maintenance Guide

## 1. Incident Response Runbook

| Alert / Symptom | Triage Steps | Immediate Mitigation |
| --- | --- | --- |
| `LibraryOsBackendDown` | Check `docker compose ps`, `docker logs libraryos-backend`, `/actuator/health` | Restart unhealthy container or rollback to previous image tag |
| `HighHttp5xxErrorRate` | Filter structured logs by `X-Correlation-ID` returned in RFC 9457 error response | Inspect DB/MinIO connectivity; disable failing optional integration flag |
| `HikariPoolExhaustion` | Check `hikaricp_connections_pending` in Grafana; inspect `pg_stat_activity` | Terminate stuck idle-in-transaction queries; tune `DB_POOL_MAX` |
| Outbox `DEAD_LETTER` events | Query `GET /api/v1/notifications/delivery-logs` or `outbox_events WHERE status='DEAD_LETTER'` | Verify SMTP host/credentials; reset `status='PENDING', retry_count=0` |
| Suspicious auth spike | Check `login_history WHERE suspicious = true` & `audit_logs` | Lock compromised account via `/api/v1/users/{id}/status` (`DEACTIVATED`) and force password reset |

## 2. Troubleshooting Common Issues
- **403 CSRF Error on Mutating Requests**: Ensure client includes `X-XSRF-TOKEN` header matching `XSRF-TOKEN` cookie (handled automatically by `apiFetch` in `frontend/src/lib/api-client.ts`).
- **409 `COPY_NOT_AVAILABLE` during Issue**: Another librarian issued or reserved the copy concurrently; verify copy status in `/librarian/inventory`.
- **Redis Unavailable**: LibraryOS catches Redis errors via `RedisConfig.errorHandler()` and falls back to PostgreSQL seamlessly; check `docker logs libraryos-redis`.

## 3. Maintenance & Continuous Improvement Strategy
- **Dependency & Security Patching**: Weekly Dependabot / `mvn versions:display-dependency-updates` / `npm audit` + Trivy container scans in GitHub Actions.
- **Database Maintenance**: Monthly `VACUUM (ANALYZE)` review on high-churn tables (`loans`, `outbox_events`, `audit_logs`); monitor GIN index bloat on `book_titles`.
- **Log & Data Retention**: Rotate container JSON logs (30 days); enforce DPDP personal data retention (3 years post-deactivation) while preserving anonymized 8-year financial ledgers.
- **API Versioning**: Breaking changes require `/api/v2` namespace with 6-month deprecation notice headers on `/api/v1`.

## 4. Future Scalability Roadmap
1. Read replicas for PostgreSQL catalog & analytics queries.
2. Optional OpenSearch sync adapter for multi-million title fuzzy search.
3. Extraction of `notification` and `digital` modules into independent worker services via `outbox_events`.
