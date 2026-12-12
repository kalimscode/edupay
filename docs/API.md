# EduPay API reference (source-derived)

Base URL for local client traffic: `http://localhost:8080` (API Gateway).

All client endpoints below are routed through the gateway. Protected endpoints require
`Authorization: Bearer <Keycloak access token>`. The issuer configured by the services
must exactly match the token's `iss` claim.

## Identity

| Method | Path | Purpose | Auth |
|---|---|---|---|
| GET | `/api/v1/users/me` | Resolve current Keycloak identity to EduPay user | Bearer token |

## Courses

| Method | Path | Purpose | Auth |
|---|---|---|---|
| POST | `/api/v1/courses` | Create course | Bearer token |
| GET | `/api/v1/courses` | List/search courses (`search`, `status`, pageable parameters) | Public/service security rules apply |
| GET | `/api/v1/courses/{id}` | Course detail | Public/service security rules apply |
| GET | `/api/v1/courses/search?q={query}` | Search courses | Public/service security rules apply |
| PUT | `/api/v1/courses/{id}` | Update course | Bearer token |
| POST | `/api/v1/courses/{id}/publish` | Publish course | Bearer token |
| DELETE | `/api/v1/courses/{id}` | Delete course | Bearer token |

Create/update request:

```json
{
  "title": "Spring Boot Masterclass",
  "description": "Build services with Spring Boot",
  "price": 79.99
}
```

## Cart

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/v1/cart` | Get current user's cart |
| POST | `/api/v1/cart/items` | Add course (`{ "courseId": 1 }`) |
| DELETE | `/api/v1/cart/items/{courseId}` | Remove course |
| DELETE | `/api/v1/cart` | Clear cart |
| POST | `/api/v1/cart/checkout` | Create an order from the cart |

All cart endpoints require a bearer token.

## Orders

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/v1/orders` | Create order |
| GET | `/api/v1/orders` | List current user's orders |
| GET | `/api/v1/orders/{orderId}` | Get owned order |

Create-order request uses `items`, each with `courseId`, `courseTitle`, `unitPrice`, and `quantity`.
The service implementation is responsible for authoritative price/title lookup; do not treat
client-supplied prices as trusted.

The `/api/v1/orders/internal/{orderId}` endpoint is service-to-service only, requires
`X-Internal-Token`, and must not be exposed through the public gateway.

## Payments

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/v1/payments` | Create/reuse an idempotent payment |
| GET | `/api/v1/payments/{paymentId}` | Get payment owned by current user |
| POST | `/api/v1/payments/webhooks/mock` | Receive signed mock-provider event |

Payment creation requires `Idempotency-Key` and a bearer token. Body:

```json
{
  "orderId": 123,
  "amount": 79.99,
  "currency": "USD"
}
```

Mock webhook body:

```json
{
  "eventId": "provider-event-123",
  "providerPaymentId": "mock-payment-123",
  "status": "SUCCEEDED",
  "signature": "<hex HMAC-SHA256>"
}
```

The signature is HMAC-SHA256 over `<providerPaymentId>:<UPPERCASE_STATUS>` using
`EDUPAY_PAYMENT_WEBHOOK_SECRET`. The webhook is for local mock testing, not a real payment
provider integration.

## Enrollments

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/v1/enrollments?courseId={id}&orderId={id}&paymentId={id}` | Create enrollment after verifying paid order/payment |
| GET | `/api/v1/enrollments/me` | List current user's enrollments |
| GET | `/api/v1/enrollments/{id}` | Get owned enrollment |

All enrollment endpoints require a bearer token.

## Notifications

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/v1/notifications/me` | List current user's notifications |
| PATCH | `/api/v1/notifications/{id}/read` | Mark owned notification as read |

Both notification endpoints require a bearer token.

## Response/error behavior

Response envelopes differ by service: some return `ApiResponse`, while others return DTOs or
lists directly. Consult the corresponding controller/DTO source for exact response schemas.
Do not assume one global response envelope. Authentication, authorization, validation,
conflict, and downstream-service errors should be verified in the runtime environment.

## OpenAPI status

This Markdown reference is intentionally source-derived. A generated Swagger/OpenAPI contract
with schema validation and live endpoint verification remains a release acceptance task; it
has not been added as an application dependency to avoid changing the currently working service
runtime merely to add API UI.
