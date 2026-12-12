# EduPay end-to-end fixes

This version fixes the payment -> order -> enrollment -> notification flow and authenticated user lookup.

## Main changes

- Payment Service no longer trusts `X-User-Id`; it resolves the current user through User Service using the JWT `Authorization` header.
- Payment Service validates the payment against the authoritative Order Service amount, currency, owner, and order status.
- Payment idempotency keys are rejected when reused by a different user/order.
- Payment outbox marks events published only after Kafka acknowledges the send.
- Order Service consumes `PAYMENT_SUCCEEDED`, marks the order PAID, and creates `ORDER_PAID` in the same transaction.
- Enrollment Service no longer trusts `X-User-Id`.
- Enrollment creation and `ENROLLMENT_CREATED` outbox creation occur in the same DB transaction.
- Existing enrollments are repaired if their `ENROLLMENT_CREATED` outbox event is missing.
- Enrollment reads are scoped to the authenticated user.
- Notification Service no longer expects a nonexistent `user_id` JWT claim; it resolves the user through User Service.
- API Gateway now routes Order, Enrollment, and Notification APIs.
- User Service role extraction is null-safe and recognizes ADMIN/INSTRUCTOR/STUDENT.

## Important existing-data note

Orders/payments created before these fixes may already have consumed their Kafka events. For the cleanest verification, create a **new order and new payment** after restarting all services.

If you need to repair an already-paid order, republish its existing `PAYMENT_SUCCEEDED` event from the Payment outbox/Kafka flow or reset the Order Service Kafka consumer group before retesting.

## Windows verification

Start infrastructure first, then start services in this order:

1. user-service (8082)
2. order-service (8084)
3. payment-service (8085)
4. enrollment-service (8086)
5. notification-service (8087)
6. api-gateway (8080)

Then obtain a Keycloak token and run the payment webhook flow.
