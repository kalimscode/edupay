# EduPay Backend v1.0.0 - Release Notes

EduPay is a Java 21 and Spring Boot microservices backend for an online course marketplace.

## Features and improvements

- Added a root Maven reactor aggregating all eight backend services.
- Added Maven Wrapper for consistent project builds.
- Added Dockerfiles and Docker Compose infrastructure configuration.
- Added environment-based configuration for database credentials, service URLs, Kafka, Redis, and Elasticsearch.
- Added PowerShell scripts for building, starting, stopping, health checks, and flow testing.
- Added Cart item removal, cart clearing, and checkout integration with Order Service.
- Improved Course Service filtering to prevent public access to draft courses.
- Improved Notification Service identity mapping, event idempotency, and ownership handling.
- Added enrollment and payment event-processing infrastructure.
- Added monitoring security configuration.
- Added GitHub Actions build and test workflow.
- Added API documentation and local validation instructions.

## Security improvements

- Removed hard-coded demo passwords from test scripts.
- Added environment-based internal service authentication.
- Added HMAC webhook signature verification.
- Disabled mock checkout by default.
- Removed the webhook secret development fallback.
- Added ownership checks for protected user resources.

## Verification status

The project has undergone source-level reviews and earlier development flow testing. However, the final source snapshot has not yet received complete release acceptance.

The following remain to be verified or completed:

- Full Maven verification against the final source.
- Successful GitHub Actions execution.
- Docker image and deployment acceptance.
- Kafka retry and dead-letter behavior.
- Outbox concurrency and cart checkout recovery.
- Payment failure and pending-order expiry handling.
- Broader security and integration testing.
- Formal OpenAPI specification.

## Important limitations

- Mock checkout browser GET and completion handlers are not implemented. Keep mock checkout disabled.
- Course draft authorization and other outstanding security checks require final verification.
- This is an educational practice project, not a production-certified payment platform.

## Documentation

- `README.md` — setup and project overview.
- `MILESTONES.md` — development progress.
- `docs/API.md` — API endpoint reference.
- `docs/LOCAL_VALIDATION.md` — local verification checklist.

---

EduPay v1.0.0 — Practice Project Release