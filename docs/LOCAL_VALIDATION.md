# Local validation plan (Windows / PowerShell)

This checklist is designed to validate EduPay without resetting local data. It deliberately does
not run `clean`, `docker compose down -v`, SQL deletes, Kafka offset resets, or a new purchase flow.

## 1. Source build and current automated tests

From `E:\edupay` (or the extracted project root):

```powershell
Set-Location E:\edupay
java -version
.\mvnw.cmd -version
.\mvnw.cmd -B verify
```

The `verify` command compiles and runs the tests without deleting existing `target` folders first.
Capture the final Maven `BUILD SUCCESS` / `BUILD FAILURE` and the test summary.

## 2. Infrastructure inventory (read-only)

```powershell
docker ps --format "table {{.Names}}`t{{.Status}}`t{{.Ports}}"
$ports = 3307,6379,8180,9092,9200
foreach ($port in $ports) {
    $result = Test-NetConnection localhost -Port $port -WarningAction SilentlyContinue
    [pscustomobject]@{ Port = $port; Reachable = $result.TcpTestSucceeded }
}
```

Do not restart existing containers as part of this inventory.

## 3. Service health (read-only)

```powershell
$ports = 8080,8081,8082,8083,8084,8085,8086,8087
$results = foreach ($port in $ports) {
    try {
        $health = Invoke-RestMethod "http://localhost:$port/actuator/health" -TimeoutSec 8
        [pscustomobject]@{ Port = $port; Status = $health.status; Result = "PASS" }
    }
    catch {
        [pscustomobject]@{ Port = $port; Status = ""; Result = "FAIL"; Error = $_.Exception.Message }
    }
}
$results | Format-Table -AutoSize
```

## 4. Authenticated API verification

Use a freshly issued Keycloak access token. Do not paste tokens/passwords into chat or commit them.
Verify the existing read-only routes first: current user, course list, current cart, order list,
current enrollments, and current notifications. Unauthenticated protected routes should return 401.

## 5. Mutating / event-flow tests

Order/payment/webhook/enrollment/notification tests create persistent records and Kafka events.
Run them only against a dedicated test user and disposable test data after confirming the test
script's exact actions. Do not reset Kafka offsets or delete MySQL volumes to make a test pass.
The project already has successful runtime flow evidence from the earlier local session; do not
create another order/payment just to reproduce that evidence unless explicitly approved.

## 6. Project-owner prerequisites

- Confirm GitHub repository owner/registry and publish the eight service images.
- Supply real secret values through local environment or a secret manager; do not send them in chat.
- Configure Keycloak realm/client/users and a routable issuer URL.
- If real payments are required, provide a payment provider account/credentials and implement its
  provider-specific integration; the current project uses a mock payment webhook.
- Review and approve any test plan that creates orders, payments, or persistent records.
