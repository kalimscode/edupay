# EduPay Milestone Tracker

This tracker separates source implementation, user-reported runtime verification, and remaining
acceptance work. A milestone is not called production-ready until the relevant build and
environment tests pass.

| ID | Milestone | Current status | Remaining acceptance criteria |
|---|---|---|---|
| M1 | Repository & Spring Boot foundation | Implemented in source | Re-run full Java 21 Maven reactor build |
| M2 | Identity & API Gateway | User-reported runtime verified | Re-run against the current archive and fresh Keycloak token |
| M3 | Course catalog | Implemented; security needs final audit | Verify role enforcement, owner isolation, DRAFT visibility |
| M4 | Cart | Implemented in source; user-reported gateway flow verified | Test add/remove/clear/checkout failure and idempotency |
| M5 | Order | User-reported successful PAID flow | Payment-failure transition, expiry/cancellation and duplicate-event tests |
| M6 | Payment | User-reported successful signed mock webhook flow | Align production webhook secret; real provider integration is out of scope |
| M7 | Enrollment & notification event chain | User-reported successful end-to-end flow | Re-run non-destructive verification against current source snapshot |
| M8 | Notification API & security | User-reported runtime checks passed | Cross-user isolation needs a second test identity; current archive has limited tests |
| M9 | End-to-end integration verification | User-reported gateway and end-to-end checks passed | Preserve prior evidence; re-run only if current archive is shown to match live source |
| M10 | Automated tests | Reopened at user's request | Expand meaningful unit, repository, API, Kafka and failure-path tests; run on CI |
| M11 | Observability & monitoring | User-confirmed already completed | Do not duplicate; confirm config remains in current source |
| M12 | Resilience & failure handling | Pending / partial | Verify retry/backoff + DLT across all consumers, outbox concurrency, cart checkout recovery |
| M13 | API documentation | Source-derived API reference added | Generate/validate formal OpenAPI schemas for all public endpoints |
| M14 | Docker deployment readiness | Dockerfiles/Compose exist | Build images and validate Compose deployment and health checks |
| M15 | CI/CD | GitHub Actions workflow added | Execute workflow on GitHub; resolve any build/test failures |
| M16 | Security review | Source-level payment hardening implemented; overall review and runtime acceptance pending | Verify mock-checkout remains disabled by default; test valid/invalid webhook HMAC; audit roles, ownership, internal routes, rate limits, secrets and TLS |
| M17 | Documentation & release | Documentation reconciliation complete; release acceptance pending | Review final diff, preserve validation evidence, complete outstanding acceptance checks, then obtain release approval |

## User-reported completed runtime evidence (from prior project sessions)

- All eight actuator health checks returned HTTP 200.
- Authenticated Gateway routes for Course, Order, Payment, Enrollment and Notification returned HTTP 200.
- Protected routes without a token returned HTTP 401.
- A successful payment/order/enrollment/notification chain was verified for Order 16 / Payment 13 / Enrollment 5 / Notification 2.
- Notification duplicate/idempotency and read behavior were checked.
- These checks were performed against the user's then-active local runtime, not this newly uploaded ZIP. Do not assume byte-for-byte source parity.


## M16 source-level security changes and outstanding acceptance

- Payment mock-checkout is controlled by `EDUPAY_MOCK_CHECKOUT_ENABLED` and defaults to
  disabled in application configuration and the service/security configuration.
- Payment creation, retry, mock-checkout lookup and signature verification enforce the
  mock-checkout feature flag in the service layer.
- The mock webhook secret no longer has a development fallback. A missing or blank
  `EDUPAY_PAYMENT_WEBHOOK_SECRET` is rejected by the payment service.
- The mock webhook endpoint remains public at the HTTP security layer because the
  mock-provider callback does not use a Keycloak bearer token; its HMAC signature must
  be verified. This is not evidence of a real payment-provider integration.
- Mock checkout GET/completion handlers have not been implemented or runtime-verified.
  Keep mock checkout disabled until the corresponding flow is implemented and tested.
- These are source/configuration findings only. They do not complete the wider M16
  authorization, ownership, internal-route, rate-limit, TLS or runtime security review.
## Test execution record for this package

- Source inspection: 8 Maven modules; 10 Java test classes.
- Existing test suite: 8 Spring context-load smoke tests plus 3 Notification unit-test methods (across 2 unit-test classes).
- Maven build attempt in this environment: BLOCKED because Maven Wrapper could not download Maven 3.9.16 from Maven Central.
- Docker runtime tests: NOT RUN in this environment.
- Do not claim this package is build-clean or production-ready until Windows/CI verification passes.

## Manual acceptance record template

Record date, commit/archive checksum, Java/Maven versions, environment, and pass/fail:
- root `mvnw -B verify`
- all eight health endpoints
- Keycloak token and invalid-token rejection
- gateway routes and unauthenticated 401 checks
- course owner/role/DRAFT visibility
- cart add/remove/clear/checkout + timeout behavior
- order creation authoritative price, duplicate request and failure lifecycle
- payment idempotency, invalid/valid HMAC and duplicate webhook
- order PAID + exactly one outbox event
- ACTIVE enrollment + exactly one enrollment event
- notification created once; replay and cross-user denial
- Kafka retry/DLT for order, enrollment and notification consumers
- multi-instance outbox concurrency
- Docker image build and Compose deployment/health checks