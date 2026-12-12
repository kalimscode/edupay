
param(
    [string]$AccessToken = $env:EDUPAY_ACCESS_TOKEN,
    [int]$PaymentId = 11
)

$ErrorActionPreference = "Stop"

$services = @(
    @{ Name = "User";    Port = 8082; Health = "http://localhost:8082/actuator/health" },
    @{ Name = "Cart";    Port = 8083; Health = "http://localhost:8083/actuator/health" },
    @{ Name = "Order";   Port = 8084; Health = "http://localhost:8084/actuator/health" },
    @{ Name = "Payment"; Port = 8085; Health = "http://localhost:8085/actuator/health" }
)

$results = [System.Collections.Generic.List[object]]::new()

function Add-Result {
    param($Service, $Test, $Status, $Details)

    $results.Add([PSCustomObject]@{
        Service = $Service
        Test    = $Test
        Status  = $Status
        Details = $Details
    })
}

Write-Host "`n=== EDUPAY BATCH 1: FOUR-SERVICE API TEST ===" -ForegroundColor Cyan

# 1. Health checks
foreach ($service in $services) {
    try {
        $health = Invoke-RestMethod -Uri $service.Health -TimeoutSec 8

        if ($health.status -eq "UP") {
            Add-Result $service.Name "Health" "PASS" "UP"
        }
        else {
            Add-Result $service.Name "Health" "FAIL" "Status: $($health.status)"
        }
    }
    catch {
        Add-Result $service.Name "Health" "FAIL" $_.Exception.Message
    }
}

# 2. Authenticated API checks
if ([string]::IsNullOrWhiteSpace($AccessToken)) {
    Write-Host "`nNo access token supplied. Authenticated tests skipped." -ForegroundColor Yellow
    Write-Host "Set EDUPAY_ACCESS_TOKEN or pass -AccessToken when running this script."
}
else {
    $headers = @{
        Authorization = "Bearer $AccessToken"
        Accept        = "application/json"
    }

    $apiTests = @(
        @{
            Service = "User"
            Test = "Get current profile"
            Url = "http://localhost:8082/api/v1/users/me"
        },
        @{
            Service = "Cart"
            Test = "Get current cart"
            Url = "http://localhost:8083/api/v1/cart"
        },
        @{
            Service = "Order"
            Test = "Get order history"
            Url = "http://localhost:8084/api/v1/orders"
        },
        @{
            Service = "Payment"
            Test = "Get existing payment"
            Url = "http://localhost:8085/api/v1/payments/$PaymentId"
        }
    )

    foreach ($test in $apiTests) {
        try {
            $response = Invoke-RestMethod `
                -Uri $test.Url `
                -Headers $headers `
                -Method Get `
                -TimeoutSec 10

            Add-Result $test.Service $test.Test "PASS" "HTTP request succeeded"
        }
        catch {
            $statusCode = "Request failed"

            if ($_.Exception.Response) {
                $statusCode = "HTTP $([int]$_.Exception.Response.StatusCode)"
            }

            Add-Result $test.Service $test.Test "FAIL" "$statusCode - $($_.Exception.Message)"
        }
    }
}

Write-Host "`n=== TEST RESULTS ===" -ForegroundColor Cyan
$results | Format-Table Service, Test, Status, Details -AutoSize -Wrap

$passed = @($results | Where-Object Status -eq "PASS").Count
$failed = @($results | Where-Object Status -eq "FAIL").Count

Write-Host "`nPassed: $passed"
Write-Host "Failed: $failed"
Write-Host "Total:  $($results.Count)"

if ($failed -gt 0) {
    Write-Host "`nSome checks failed. Review the service console and error details." -ForegroundColor Yellow
}
else {
    Write-Host "`nAll executed checks passed." -ForegroundColor Green
}
