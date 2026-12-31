# Order lifecycle and failed payments

## States

`PENDING_PAYMENT` can move to `PAID` or `CANCELLED`. No other transition is allowed from `PENDING_PAYMENT`,
and `PAID` or `CANCELLED` never go back. `REFUNDED` is reserved for a future refund flow.

## Cases

| Case | Result |
|---|---|
| Payment succeeds | Order `PAID`, `ORDER_PAID` published, student enrolled |
| Payment fails | Order stays `PENDING_PAYMENT` so the student can retry |
| Not paid within 30 minutes | Order `CANCELLED`, `ORDER_CANCELLED` published |
| Success arrives after cancellation | No enrollment, `ORDER_REFUND_REQUIRED` published |
| Same event delivered again | No second state change or event |
| Consumer keeps failing | Two retries, then the record goes to `<topic>.DLT` |

## Why choreography

The flow has three steps and one compensation, so services react to events without a central orchestrator.
An orchestrator would be worth it once refunds add steps that must be undone in order.

## Concurrency

Payment and expiry can touch the same order at once. A version column makes one of them fail and be retried
against the new state.

## Open items

- Nothing consumes `ORDER_REFUND_REQUIRED` yet; refunds are manual.
- Nothing replays dead letter topics automatically.
- A student can still pay again for a course they already own.
- Cart checkout has no idempotency key, so a retry after a timeout can create a second order.
