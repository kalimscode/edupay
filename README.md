# EduPay Backend

EduPay is a Java 21 and Spring Boot microservices backend for an online course marketplace. It provides REST APIs for users, courses, carts, orders, payments, enrollments, and notifications.

**Project type:** Practice / educational project  
**Release:** v2.0.0 (unreleased)  
**Frontend:** Not included

This repository is intended for local development, learning, and demonstration. It is not a certified production deployment.

## Services

| Service | Port | Responsibility |
|---|---:|---|
| API Gateway | 8080 | Routing, JWT validation, rate limiting |
| Course Service | 8081 | Course management, publishing, search |
| User Service | 8082 | Keycloak identity mapping |
| Cart Service | 8083 | Shopping cart |
| Order Service | 8084 | Checkout and order lifecycle |
| Payment Service | 8085 | Payment processing and signed webhook |
| Enrollment Service | 8086 | Paid-order enrollment |
| Notification Service | 8087 | User notifications |

## Technology

- Java 21
- Spring Boot
- Maven multi-module project
- MySQL 8.4
- Apache Kafka
- Redis
- Keycloak
- Elasticsearch
- Docker Compose

## Architecture

Client requests enter through the API Gateway and are routed to the relevant service.

### Purchase flow

1. A user creates an order for published courses.
2. Payment Service creates a payment.
3. A signed payment webhook reports the payment result.
4. Payment Service publishes payment events.
5. Order Service validates the payment and updates the order.
6. Enrollment Service processes paid orders and creates enrollments.
7. Notification Service consumes enrollment events and creates notifications.

The event-driven flow uses Kafka topics including:

- `course.events`
- `payment.events`
- `order.events`
- `enrollment.events`

## Infrastructure ports

| Component | Port |
|---|---:|
| MySQL | 3307 |
| Keycloak | 8180 |
| Kafka | 9092 |
| Redis | 6379 |
| Elasticsearch | 9200 |
| Kibana (optional) | 5601 |

## Prerequisites

- Windows 10/11
- JDK 21
- Docker Desktop with WSL2
- PowerShell 5.1 or PowerShell 7
- Internet access for the initial Maven Wrapper download
- Required ports available

## Getting started

Run the following commands from the repository root.

### 1. Configure environment

Copy the example environment file:

```powershell
Copy-Item .env.example .env
```

Configure your local database credentials and secrets in `.env`.

Set strong, random values for:

- `EDUPAY_INTERNAL_TOKEN`
- `EDUPAY_PAYMENT_WEBHOOK_SECRET`

The internal token must match between services that communicate through protected internal endpoints. The webhook secret must match the Payment Service configuration and the signature used by webhook requests.

Never commit `.env` or share its secrets.

### 2. Start infrastructure

```powershell
.\start-infrastructure.ps1
docker ps
```

Kibana and Prometheus are optional. Prometheus reads the scrape password from
`infrastructure/prometheus/monitoring_password.txt` (same value as `EDUPAY_MONITORING_PASSWORD`). To start them:

```powershell
docker compose -f infrastructure/docker/docker-compose.yml --profile observability up -d
```

Existing MySQL volumes are not automatically reinitialized when initialization scripts change. Do not delete volumes unless you intentionally want to erase local database data.

### 3. Configure Keycloak

The repository includes a sanitized realm template:

`infrastructure/keycloak/templates/edupay-realm.template.json`

For a fresh local setup:

```powershell
Copy-Item .\infrastructure\keycloak\templates\edupay-realm.template.json .\infrastructure\keycloak\import\edupay-realm.json
```

Start Keycloak and import the realm. Create local test users through the Keycloak Admin Console and assign the required application roles.

The local issuer is:

`http://localhost:8180/realms/edupay`

The issuer configured in the services must match the token issuer exactly. Change local default credentials before using the environment outside your private development machine.

### 4. Build the project

```powershell
.\build-edupay.ps1
```

Or run Maven directly:

```powershell
.\mvnw.cmd -B verify
```

The root Maven project aggregates all eight services.

### 5. Start services

```powershell
.\start-edupay.ps1
```

The startup script launches services in dependency-aware order and waits for health checks.

Alternatively, start individual services from IntelliJ.

### 6. Check service health

```powershell
$ports = 8080,8081,8082,8083,8084,8085,8086,8087

foreach ($port in $ports) {
    try {
        $result = Invoke-RestMethod "http://localhost:$port/actuator/health"
        Write-Host "Port $port : $($result.status)"
    }
    catch {
        Write-Host "Port $port : health check failed"
    }
}
```

## API entry point

Gateway:

`http://localhost:8080`

Base API paths:

- `/api/v1/users`
- `/api/v1/courses`
- `/api/v1/cart`
- `/api/v1/orders`
- `/api/v1/payments`
- `/api/v1/enrollments`
- `/api/v1/notifications`

Most protected endpoints require a Keycloak bearer token.

### Signed mock payment webhook

After creating a payment, use the returned provider payment ID:

```powershell
.\send-mock-webhook.ps1 -ProviderPaymentId 'mock_xxx' -Status SUCCEEDED
```

The script reads the webhook secret from `.env` and generates an HMAC-SHA256 signature.

Mock checkout browser GET and completion handlers are not implemented. Keep the mock-checkout feature disabled.

## Testing

Run the complete Maven verification suite:

```powershell
.\mvnw.cmd -B verify
```

Run an individual service's tests:

```powershell
Set-Location .\notification-service
..\mvnw.cmd -B verify
Set-Location ..
```

Existing PowerShell flow-test scripts are also included. Review their contents and test data before running them against databases containing data you want to preserve.

### End-to-end tests

With the infrastructure running:

```powershell
.\mvnw.cmd -B -DskipTests package
python e2e/run.py
```

The script starts all services, then checks the purchase flow, access control, duplicate and concurrent
events, order expiry, recovery from a stopped service and a light load. It creates test users and courses,
so run it against a disposable local database. CI runs it on every push to `v2` and `main`.

## Documentation

- `docs/API.md` — source-derived API reference
- `docs/LOCAL_VALIDATION.md` — local validation checklist
- `docs/design/order-lifecycle.md` — order states and failure handling
- `CHANGELOG.md` — release history
- `.github/workflows/build-test.yml` — CI workflow

## Known limitations

- Payments use a local mock provider; there is no real payment gateway.
- Refunds are flagged by event but not executed.
- No distributed tracing or cloud deployment yet.
- See [the order lifecycle design](docs/design/order-lifecycle.md) for open items.

## Stop infrastructure

```powershell
.\stop-infrastructure.ps1
```

This stops containers while preserving volumes. Avoid `docker compose down -v` during normal development because it deletes persisted data.

---
