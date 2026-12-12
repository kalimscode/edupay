param(
    [Parameter(Mandatory=$true)][string]$ProviderPaymentId,
    [Parameter(Mandatory=$true)][ValidateSet("SUCCEEDED","FAILED")][string]$Status
)

$ErrorActionPreference = "Stop"
$secret = $env:EDUPAY_PAYMENT_WEBHOOK_SECRET
$envFile = Join-Path $PSScriptRoot ".env"
if ((-not $secret) -and (Test-Path $envFile)) {
    $line = Get-Content $envFile | Where-Object { $_ -match '^\s*EDUPAY_PAYMENT_WEBHOOK_SECRET=' } | Select-Object -First 1
    if ($line) { $secret = ($line -split "=",2)[1].Trim() }
}
if (-not $secret -or $secret -match "REPLACE_WITH") {
    throw "Set EDUPAY_PAYMENT_WEBHOOK_SECRET in .env to the same value used by payment-service."
}

$data = "$ProviderPaymentId`:$($Status.ToUpperInvariant())"
$hmac = New-Object System.Security.Cryptography.HMACSHA256
$hmac.Key = [System.Text.Encoding]::UTF8.GetBytes($secret)
$hash = $hmac.ComputeHash([System.Text.Encoding]::UTF8.GetBytes($data))
$signature = [BitConverter]::ToString($hash).Replace("-", "").ToLowerInvariant()

$body = @{
    eventId = [Guid]::NewGuid().ToString()
    providerPaymentId = $ProviderPaymentId
    status = $Status.ToUpperInvariant()
    signature = $signature
} | ConvertTo-Json

Invoke-RestMethod -Method Post `
    -Uri "http://localhost:8085/api/v1/payments/webhooks/mock" `
    -ContentType "application/json" `
    -Body $body
Write-Host "Mock webhook sent for $ProviderPaymentId with status $Status."
