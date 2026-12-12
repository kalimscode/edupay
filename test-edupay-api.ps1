param(
    [string]$Username = "instructor1",
    [Parameter(Mandatory=$true)][string]$Password,
    [string]$CheckoutUrl = "http://localhost:8085/api/v1/payments/mock/mock_d66c91e5-c757-4c67-8137-c431a323eee2",
    [long]$PaymentId = 11,
    [switch]$CompletePayment
)
$ErrorActionPreference = "Stop"

function Get-Token {
    $response = Invoke-RestMethod -Method Post `
        -Uri "http://localhost:8180/realms/edupay/protocol/openid-connect/token" `
        -ContentType "application/x-www-form-urlencoded" `
        -Body @{ grant_type = "password"; client_id = "edupay-api"; username = $Username; password = $Password; scope = "openid" }
    return $response.access_token
}
function Assert-Status([string]$Name, [int]$Expected, [scriptblock]$Request) {
    try { & $Request; $actual = 200 }
    catch {
        if ($_.Exception.Response) { $actual = [int]$_.Exception.Response.StatusCode }
        elseif ($_.Exception.Message -match 'status code (\d{3})') { $actual = [int]$Matches[1] }
        else { Write-Host "FAIL $Name - $($_.Exception.Message)" -ForegroundColor Red; return }
    }
    if ($actual -eq $Expected) { Write-Host "PASS $Name ($actual)" -ForegroundColor Green }
    else { Write-Host "FAIL $Name expected $Expected got $actual" -ForegroundColor Red }
}

$token = Get-Token
$headers = @{ Authorization = "Bearer $token" }
Write-Host "`n--- Non-mutating API/security tests ---" -ForegroundColor Cyan
Assert-Status "User profile with valid token" 200 { Invoke-RestMethod "http://localhost:8080/api/v1/users/me" -Headers $headers | Out-Null }
Assert-Status "Payment without token" 401 { Invoke-WebRequest -Method Post -Uri "http://localhost:8080/api/v1/payments" -ErrorAction Stop | Out-Null }
Assert-Status "Payment with invalid token" 401 { Invoke-WebRequest -Method Post -Uri "http://localhost:8080/api/v1/payments" -Headers @{ Authorization = "Bearer abc" } -ErrorAction Stop | Out-Null }
Assert-Status "Missing Idempotency-Key" 400 { Invoke-WebRequest -Method Post -Uri "http://localhost:8080/api/v1/payments" -Headers $headers -ContentType "application/json" -Body '{"orderId":1,"amount":79.99,"currency":"USD"}' -ErrorAction Stop | Out-Null }
Assert-Status "Gateway blocks internal order endpoint" 403 { Invoke-WebRequest -Uri "http://localhost:8080/api/v1/orders/internal/1" -Headers $headers -ErrorAction Stop | Out-Null }
Assert-Status "Payment health" 200 { Invoke-RestMethod "http://localhost:8085/actuator/health" | Out-Null }
Assert-Status "Checkout page is public and loads" 200 { $script:checkoutPage = Invoke-WebRequest -Uri $CheckoutUrl -Method Get -ErrorAction Stop; if ($script:checkoutPage.Content -notmatch 'Simulate successful payment') { throw 'Checkout HTML did not contain the success action.' } }
Assert-Status "Get own payment by ID" 200 { Invoke-RestMethod "http://localhost:8085/api/v1/payments/$PaymentId" -Headers $headers | Out-Null }

if ($CompletePayment) {
    Write-Host "`nWARNING: This changes payment $PaymentId to SUCCEEDED and can trigger order-paid/enrollment events." -ForegroundColor Yellow
    $confirm = Read-Host "Type COMPLETE to confirm this database-changing test"
    if ($confirm -eq "COMPLETE") {
        $completeUrl = $CheckoutUrl.TrimEnd('/') + "/complete"
        $response = Invoke-WebRequest -Method Post -Uri $completeUrl -ContentType "application/x-www-form-urlencoded" -Body @{ status = "SUCCEEDED" } -ErrorAction Stop
        Write-Host "Checkout completion HTTP status: $([int]$response.StatusCode)"
        Start-Sleep -Seconds 3
        $payment = Invoke-RestMethod "http://localhost:8085/api/v1/payments/$PaymentId" -Headers $headers
        Write-Host "Payment status after completion: $($payment.status)"
        if ($payment.status -ne "SUCCEEDED") { throw "Payment did not reach SUCCEEDED status." }
    } else {
        Write-Host "Skipped state-changing payment completion test."
    }
}
Write-Host "`nFinished API checks. Note: HTTP results only reflect the code currently running; restart services after applying fixes." -ForegroundColor Cyan
