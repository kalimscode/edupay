[CmdletBinding()]
param(
    [string]$ProjectRoot = "E:\edupay",
    [string]$Username = "instructor1",
    
    [switch]$SkipMavenTests
)

$ErrorActionPreference = "Continue"
$script:Results = [System.Collections.Generic.List[object]]::new()
$script:Token = $null

function Add-Result {
    param([string]$Name, [bool]$Passed, [string]$Details = "")
    $status = if ($Passed) { "PASS" } else { "FAIL" }
    $script:Results.Add([pscustomobject]@{
        Test = $Name
        Result = $status
        Details = $Details
    })
    $color = if ($Passed) { "Green" } else { "Red" }
    $suffix = if ($Details) { " - $Details" } else { "" }
    Write-Host "[$status] $Name$suffix" -ForegroundColor $color
}

function Get-HttpStatus {
    param(
        [Parameter(Mandatory=$true)][string]$Method,
        [Parameter(Mandatory=$true)][string]$Uri,
        [hashtable]$Headers = @{},
        [object]$Body = $null,
        [int]$TimeoutSec = 20
    )

    try {
        $p = @{
            Method = $Method
            Uri = $Uri
            Headers = $Headers
            TimeoutSec = $TimeoutSec
            ErrorAction = "Stop"
        }
        if ($null -ne $Body) {
            $p.ContentType = "application/json"
            $p.Body = ConvertTo-Json -InputObject $Body -Depth 10 -Compress
        }
        $response = Invoke-WebRequest @p
        return [int]$response.StatusCode
    }
    catch {
        $resp = $_.Exception.Response
        if ($null -ne $resp) {
            try { return [int]$resp.StatusCode.value__ } catch {}
            try { return [int]$resp.StatusCode } catch {}
        }
        if ($_.Exception.Message -match '\b(401|403|404|400|409|429|500|502|503)\b') {
            return [int]$Matches[1]
        }
        throw
    }
}

function Test-Http {
    param(
        [string]$Name,
        [string]$Uri,
        [int[]]$Expected = @(200),
        [string]$Method = "GET",
        [hashtable]$Headers = @{},
        [int]$TimeoutSec = 20
    )
    try {
        $actual = Get-HttpStatus -Method $Method -Uri $Uri -Headers $Headers -TimeoutSec $TimeoutSec
        $ok = $Expected -contains $actual
        Add-Result $Name $ok ("HTTP {0}; expected {1}" -f $actual, ($Expected -join "/"))
    }
    catch {
        Add-Result $Name $false $_.Exception.Message
    }
}

function Test-Tcp {
    param([string]$Name, [string]$HostName, [int]$Port)
    $client = $null
    try {
        $client = [System.Net.Sockets.TcpClient]::new()
        $async = $client.BeginConnect($HostName, $Port, $null, $null)
        $ok = $async.AsyncWaitHandle.WaitOne(3000, $false)
        if ($ok -and $client.Connected) {
            $client.EndConnect($async)
            Add-Result $Name $true "TCP $Port reachable"
        } else {
            Add-Result $Name $false "TCP $Port did not connect within 3 seconds"
        }
    }
    catch {
        Add-Result $Name $false $_.Exception.Message
    }
    finally {
        if ($client) { $client.Close() }
    }
}

Write-Host "`n========== EDUPAY COMPLETE SAFE TEST SUITE ==========" -ForegroundColor Cyan
Write-Host "Project: $ProjectRoot"
Write-Host "Mode: READ-ONLY runtime checks; Maven tests do not intentionally create business records."
Write-Host "No checkout, payment webhook, order creation, cart mutation, or enrollment creation is performed."

if (-not (Test-Path (Join-Path $ProjectRoot "api-gateway\pom.xml"))) {
    throw "Project root not found or incomplete: $ProjectRoot"
}
Set-Location $ProjectRoot
$mavenWrapper = Join-Path $ProjectRoot "mvnw.cmd"
if (!(Test-Path $mavenWrapper)) { throw "Maven wrapper missing: $mavenWrapper" }

# A. Compile and run each existing Maven test suite serially.
# The archive contains one contextLoads() test per service; these are startup/context checks,
# not comprehensive business-logic unit tests.
if (-not $SkipMavenTests) {
    $services = @(
        "api-gateway", "user-service", "course-service", "cart-service",
        "order-service", "payment-service", "enrollment-service", "notification-service"
    )
    $logs = Join-Path $ProjectRoot "test-results"
    New-Item -ItemType Directory -Path $logs -Force | Out-Null

    foreach ($service in $services) {
        Write-Host "`n--- Maven tests: $service ---" -ForegroundColor Cyan
        $servicePath = Join-Path $ProjectRoot $service
        $logPath = Join-Path $logs "$service-test.log"
        Push-Location $servicePath
        try {
            & $mavenWrapper -B -DforkCount=0 test 2>&1 | Tee-Object -FilePath $logPath
            $exit = $LASTEXITCODE
            Add-Result "Maven test suite: $service" ($exit -eq 0) "mvn exit code $exit; log: $logPath"
        }
        catch {
            Add-Result "Maven test suite: $service" $false $_.Exception.Message
        }
        finally {
            Pop-Location
        }
    }
} else {
    Write-Host "`nSkipping Maven tests by request." -ForegroundColor Yellow
}

# B. Infrastructure TCP checks.
Write-Host "`n--- Infrastructure connectivity ---" -ForegroundColor Cyan
Test-Tcp "MySQL" "localhost" 3307
Test-Tcp "Keycloak" "localhost" 8180
Test-Tcp "Kafka" "localhost" 9092
Test-Tcp "Redis" "localhost" 6379

# C. Direct health endpoints.
Write-Host "`n--- Direct service health ---" -ForegroundColor Cyan
$health = @(
    @{ Name = "API Gateway"; Url = "http://localhost:8080/actuator/health" },
    @{ Name = "Course Service"; Url = "http://localhost:8081/actuator/health" },
    @{ Name = "User Service"; Url = "http://localhost:8082/actuator/health" },
    @{ Name = "Cart Service"; Url = "http://localhost:8083/actuator/health" },
    @{ Name = "Order Service"; Url = "http://localhost:8084/actuator/health" },
    @{ Name = "Payment Service"; Url = "http://localhost:8085/actuator/health" },
    @{ Name = "Enrollment Service"; Url = "http://localhost:8086/actuator/health" },
    @{ Name = "Notification Service"; Url = "http://localhost:8087/actuator/health" }
)
foreach ($item in $health) {
    Test-Http "$($item.Name) direct health" $item.Url @(200) "GET" @{} 30
}

# D. Keycloak realm discovery and token grant.
Write-Host "`n--- Keycloak authentication ---" -ForegroundColor Cyan
Test-Http "Keycloak realm OpenID configuration" `
    "http://localhost:8180/realms/edupay/.well-known/openid-configuration" @(200) "GET" @{} 30

$securePassword = Read-Host "Keycloak password for $Username" -AsSecureString
$credential = [System.Management.Automation.PSCredential]::new("edupay-test", $securePassword)
$plainPassword = $credential.GetNetworkCredential().Password

try {
    $tokenResponse = Invoke-RestMethod `
        -Method POST `
        -Uri "http://localhost:8180/realms/edupay/protocol/openid-connect/token" `
        -ContentType "application/x-www-form-urlencoded" `
        -Body @{
            client_id = "edupay-api"
            grant_type = "password"
            username = $Username
            password = $plainPassword
            scope = "openid"
        } `
        -TimeoutSec 45 `
        -ErrorAction Stop

    if (-not [string]::IsNullOrWhiteSpace($tokenResponse.access_token)) {
        $script:Token = [string]$tokenResponse.access_token
        Add-Result "Keycloak password-grant token" $true "Access token received (not displayed)"
    } else {
        Add-Result "Keycloak password-grant token" $false "No access_token in response"
    }
}
catch {
    Add-Result "Keycloak password-grant token" $false $_.Exception.Message
}
finally {
    $plainPassword = $null
    $credential = $null
    if ($securePassword) {
        $securePassword.Dispose()
    }
}
# E. Authentication boundary checks and read-only authenticated GETs.
Write-Host "`n--- API security and read-only route checks ---" -ForegroundColor Cyan
$protected = @(
    @{ Name = "User profile"; Path = "/api/v1/users/me" },
    @{ Name = "Cart"; Path = "/api/v1/cart" },
    @{ Name = "Orders"; Path = "/api/v1/orders" },
    @{ Name = "Payment collection probe"; Path = "/api/v1/payments/999999999" },
    @{ Name = "My enrollments"; Path = "/api/v1/enrollments/me" },
    @{ Name = "My notifications"; Path = "/api/v1/notifications/me" }
)

foreach ($item in $protected) {
    Test-Http "Unauthenticated $($item.Name) rejected" `
        ("http://localhost:8080" + $item.Path) @(401,403) "GET" @{} 20
}

Test-Http "Invalid bearer token rejected" `
    "http://localhost:8080/api/v1/users/me" @(401) "GET" `
    @{ Authorization = "Bearer definitely-invalid-token" } 20

# Gateway must deny the service-only internal endpoint regardless of user JWT.
Test-Http "Gateway blocks internal order endpoint" `
    "http://localhost:8080/api/v1/orders/internal/1" @(403) "GET" @{} 20

# Course catalogue is intentionally public in this project.
Test-Http "Public course catalogue through gateway" `
    "http://localhost:8080/api/v1/courses" @(200) "GET" @{} 30

if ($script:Token) {
    $auth = @{ Authorization = "Bearer $script:Token" }

    Test-Http "Authenticated user profile" `
        "http://localhost:8080/api/v1/users/me" @(200) "GET" $auth 30
    Test-Http "Authenticated cart read" `
        "http://localhost:8080/api/v1/cart" @(200) "GET" $auth 30
    Test-Http "Authenticated order list read" `
        "http://localhost:8080/api/v1/orders" @(200) "GET" $auth 30
    Test-Http "Authenticated enrollment list read" `
        "http://localhost:8080/api/v1/enrollments/me" @(200) "GET" $auth 30
    Test-Http "Authenticated notification list read" `
        "http://localhost:8080/api/v1/notifications/me" @(200) "GET" $auth 30
    Test-Http "Authenticated payment missing-ID response" `
        "http://localhost:8080/api/v1/payments/999999999" @(400,404) "GET" $auth 30
} else {
    Add-Result "Authenticated gateway GET checks" $false "Skipped because Keycloak token was unavailable"
}

# F. Direct internal endpoint must reject missing shared secret.
Test-Http "Direct order internal endpoint rejects missing X-Internal-Token" `
    "http://localhost:8084/api/v1/orders/internal/1" @(403) "GET" @{} 20

# G. Summary and machine-readable results.
Write-Host "`n========== FINAL TEST SUMMARY ==========" -ForegroundColor Cyan
$script:Results | Format-Table -AutoSize
$passed = @($script:Results | Where-Object Result -eq "PASS").Count
$failed = @($script:Results | Where-Object Result -eq "FAIL").Count
$total = $script:Results.Count
Write-Host "Passed: $passed   Failed: $failed   Total: $total" -ForegroundColor Cyan

$resultsDir = Join-Path $ProjectRoot "test-results"
New-Item -ItemType Directory -Path $resultsDir -Force | Out-Null
$script:Results | Export-Csv (Join-Path $resultsDir "complete-safe-test-results.csv") -NoTypeInformation
Write-Host "CSV report: $(Join-Path $resultsDir 'complete-safe-test-results.csv')"

if ($failed -gt 0) {
    Write-Host "Some checks failed. Review the test details and Maven logs." -ForegroundColor Red
    exit 1
}
Write-Host "ALL EXECUTED CHECKS PASSED." -ForegroundColor Green
