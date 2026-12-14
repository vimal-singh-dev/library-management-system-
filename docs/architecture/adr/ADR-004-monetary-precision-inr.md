# ADR-004: Monetary Precision, INR Default & Sandbox Payment Abstraction

- **Status**: Accepted
- **Date**: 2026-12-14

## Context
Floating-point arithmetic (`double`/`float`) introduces rounding drift in fines, partial payments, and refunds. Live payment gateways require explicit merchant credentials and regulatory approval.

## Decision
Use Java `BigDecimal` (`scale=2`, `RoundingMode.HALF_UP`) mapped to PostgreSQL `NUMERIC(12,2)` for all monetary fields, defaulting currency to `INR` (configurable per institution). Implement `PaymentGatewayProvider` with a full `SandboxPaymentProvider` (HMAC-SHA256 signed webhooks, idempotency keys, duplicate webhook rejection, partial payments, refunds) and keep live Razorpay/Stripe adapters disabled unless explicitly enabled with secrets.

## Consequences
- **Pros**: Exact rupee/paise arithmetic; complete end-to-end payment testing without external financial risk.
