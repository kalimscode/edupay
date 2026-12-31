# Changelog

## 2.0.0 (unreleased)

### Fixed
- Cart checkout returned HTTP 500 because the order response could not be read.
- Updating a draft course could make it publicly readable through the cache.
- A late payment could move a cancelled order to paid.
- Order and enrollment consumers dropped events after repeated failures.
- Concurrent first logins could return HTTP 500.
- Prometheus mounted the wrong configuration directory.

### Added
- End-to-end, security, recovery and light load tests, run in CI.
- Cancellation of unpaid orders, and a refund-required event for late payments.
- Version columns on orders and payments (Flyway migrations).
- Outbox backlog metric and Prometheus alert rules.
- Rate limits on cart, order and payment routes.
- Tests for payment webhooks, order lifecycle, duplicate events and draft visibility.
- CI job that builds all Docker images.

### Changed
- Course quantity in an order must be 1.
- Prometheus now starts only with the `observability` profile.

## 1.0.0
- Eight services, Keycloak security, Kafka with outbox, Docker Compose.
