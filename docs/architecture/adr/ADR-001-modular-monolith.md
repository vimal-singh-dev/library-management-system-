# ADR-001: Modular Monolith Architecture

- **Status**: Accepted
- **Date**: 2026-12-14

## Context
LibraryOS requires strong ACID transactions across circulation, inventory copy states, reservation allocation, and fine generation while remaining maintainable for future scale.

## Decision
Build the backend as a **Spring Boot Modular Monolith** with strict package-by-feature boundaries (`com.libraryos.<module>`), avoiding premature distributed transactions (2PC/Sagas) while using an `outbox_events` table for asynchronous notifications and eventual extraction.

## Consequences
- **Pros**: Single atomic PostgreSQL transaction for Issue/Return/Fine/Outbox; fast local developer onboarding; simpler CI/CD.
- **Cons**: Requires discipline not to leak internal JPA entities across module boundaries (enforced by DTO boundaries and ArchUnit/code review).
