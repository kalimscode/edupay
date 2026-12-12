# EduPay review – payment 401/500 and full-app issues

NOTE: changes were NOT compiled or run here (Maven Central is unreachable from my sandbox and
there is no Keycloak/Kafka/MySQL). Run `mvn clean verify` per service and re-test the flow.

## A. Why payment-service gave 401 / 500 (root causes)

| # | Symptom | Cause | Status |
|---|---------|-------|--------|
| 1 | 401 after ~5 min | Keycloak access token lifespan = 300 s. payment-service re-validates the token AND forwards it to user-service and order-service, so any of the 3 hops rejects it. | Realm lifespan -> 1800 s (only applies on a fresh realm import; for an existing realm: Keycloak admin > Realm settings > Tokens). Always fetch a fresh token. |
| 2 | 401 on webhook | Webhook called through gateway (:8080) -> gateway requires a JWT for every route. | Gateway now permits POST /api/v1/payments/webhooks/** |
| 3 | 401 with a "good" token | Issuer mismatch: token minted via `127.0.0.1:8180` (or another host) but services expect `http://localhost:8180/realms/edupay`. | Use exactly `localhost:8180` to get the token. |
| 4 | 500 instead of 401/400/404 | payment-service had NO exception handler: IllegalArgumentException (bad amount/order/not owner), downstream 401/404 (RestClientResponseException), service-down (ResourceAccessException) all became 500. | Added GlobalExceptionHandler (400/401/403/404/409/502/503). |
| 5 | 500 on 2nd payment for an order | `payments.uk_payment_order` UNIQUE: retry (new Idempotency-Key) after FAILED / double click -> DataIntegrityViolation. | Retry now reuses the payment row (FAILED -> new attempt), in-flight returns existing, SUCCEEDED -> 409. |
| 6 | 500 on first login | user-service `/users/me` get-or-create races on unique keycloak id when 2 requests arrive together. | NOT fixed (see B-14). |
| 7 | 500 when a service is down | user/order service unreachable. | Now 503. |

## B. All issues found

### Critical / security
1. **order-service marked orders PAID on PAYMENT_FAILED** – consumer deserialised every `payment.events` message as PaymentSucceededEvent. FIXED (event-type header + legacy fallback).
2. **Client-controlled prices** – order-service trusted `unitPrice`/`courseTitle` from the request (checkout a course for $0). FIXED: price/title/status read from course-service; duplicate courses rejected.
3. **Free enrollment** – POST /api/v1/enrollments let any user enroll in any course. FIXED: requires a PAID order of the caller containing the course.
4. **Enrollment never worked from Kafka** – enrollment-service called `/api/v1/orders/internal/{id}` unauthenticated (401) and the endpoint did not exist. FIXED: internal endpoint + `X-Internal-Token` shared secret (`edupay.internal.token` / env `EDUPAY_INTERNAL_TOKEN`), denied at gateway.
5. **Webhook unauthenticated & unsigned** – anyone could POST SUCCEEDED for a providerPaymentId. FIXED: HMAC-SHA256 verification. `edupay.payment.webhook.secret` is EMPTY by default (= skipped, dev only). Set it, then signature = hex(HMAC_SHA256(secret, "<providerPaymentId>:<status>")).
6. DRAFT courses readable by anyone (GET /courses/** permitAll, no status filter) – not fixed.
7. Secrets/config hard-coded (DB passwords, `localhost:9092` in Kafka config classes of order/enrollment, localhost URLs in cart/course clients) – not fixed.
8. Only course-service maps Keycloak roles; other services have no role checks (any user is "STUDENT" semantically). Realm has no STUDENT user, only 2 instructors.

### Infrastructure
9. docker-compose creates only `course_db`; user/cart/order/payment/enrollment/notification DBs and grants didn't exist -> those services fail at Flyway/startup. FIXED via `infrastructure/docker/mysql-init/01-create-databases.sql` (runs only on an EMPTY volume; for the existing volume run it once: `docker exec -i edupay-mysql mysql -uroot -proot < infrastructure/docker/mysql-init/01-create-databases.sql`).
10. Keycloak image `:latest` (unpinned), ES 512 MB heap + Kibana on a dev laptop -> the "Docker keeps stopping" symptom in your notes is likely memory; consider dropping Kibana.
11. payment-service logged security at TRACE / web at DEBUG – FIXED (INFO).

### Reliability / correctness
12. Kafka consumers use default error handling (10 quick retries then the record is dropped, no DLT) in order/enrollment/notification – a transient failure loses the event.
13. Outbox publishers have no row locking (duplicate publishes with >1 instance); enrollment's publisher holds a DB transaction open during Kafka `.get()`; course publisher marks published async.
14. user-service: get-or-create race (see A6); role/claims changes are not synced for existing users.
15. Order lifecycle incomplete: PAYMENT_FAILED not handled, no cancel/expiry of PENDING_PAYMENT orders; currency hard-coded USD; payment fails only via manual webhook.
16. Mock `checkoutUrl` (`/api/v1/payments/mock/{id}`) has no controller (404).
17. cart-service: no remove/clear item, no checkout -> order link, no exception handler (IllegalStateException = 500) – handler FIXED, rest not.
18. enrollment/cart/user lacked exception handlers – enrollment + cart FIXED; user-service not.
19. Gateway: rate limiting only on users/courses routes; payments/orders unprotected.
20. Duplicate UserClient/ApiResponse code in 6 services (extract a shared lib); `System.out` logging in several places; empty `<name/>`, `<license/>` in poms.

## C. Files changed
payment-service: exception/GlobalExceptionHandler (new), service/PaymentService, entity/Payment, dto/CreatePaymentRequest, outbox/OutboxPublisher, application.properties
order-service: consumer/PaymentSucceededConsumer, client/CourseClient (new), service/OrderService, controller/OrderController, config/SecurityConfig, exception/GlobalExceptionHandler, application.properties
enrollment-service: client/OrderClient, config/RestClientConfig, controller/EnrollmentController, exception/GlobalExceptionHandler (new), application.properties
cart-service: exception/GlobalExceptionHandler (new)
api-gateway: security/SecurityConfig
infrastructure: docker-compose.yml, mysql-init/01-create-databases.sql (new), keycloak realm (token lifespan)

## D. Re-test order
1. `docker compose up -d` (create DBs first if the volume already exists). 2. Start user(8082) -> course(8081) -> order(8084) -> payment(8085) -> enrollment(8086) -> notification(8087) -> gateway(8080).
3. Fresh token from `http://localhost:8180/realms/edupay/protocol/openid-connect/token`. 4. Create order (only `courseId` + `quantity` are used now), POST /api/v1/payments with `Idempotency-Key`, then POST the webhook (SUCCEEDED) and verify order PAID -> enrollment -> notification.
