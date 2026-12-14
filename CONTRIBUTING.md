# Contributing to LibraryOS

Thank you for contributing to **LibraryOS**.

## Engineering Standards
- Follow **SOLID**, **DRY**, **KISS**, and **Clean Architecture** module boundaries.
- Do not bypass server-side authorization or expose JPA entities directly in REST controllers.
- Write unit and integration tests for all new business logic and API endpoints.
- Ensure all frontend changes meet **WCAG 2.2 AA** accessibility criteria.

## Commit Convention
Use [Conventional Commits](https://www.conventionalcommits.org/):
- `feat(circulation): enforce reservation check during renewal`
- `fix(finance): exclude institutional holidays from overdue fine calculation`
- `docs(requirements): add PRD and MoSCoW prioritization matrix`
- `test(circulation): add Testcontainers concurrent issue spec`
- `chore(ci): configure Trivy container scanning gate`

## Pull Request Checklist
1. All unit, integration, and lint checks pass locally.
2. Flyway migrations are forward-only, idempotent-safe, and tested on a clean schema.
3. No secrets, tokens, or personal data are committed.
4. Documentation and `CHANGELOG.md` are updated where relevant.
