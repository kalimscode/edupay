
$ErrorActionPreference = "Continue"

$root = "E:\edupay"
$services = @(
    "payment-service",
    "enrollment-service",
    "notification-service"
)

$results = @()

$env:MAVEN_OPTS = "-Xms64m -Xmx384m -XX:MaxMetaspaceSize=256m -XX:+UseSerialGC"

foreach ($service in $services) {
    Write-Host ""
    Write-Host "========================================"
    Write-Host "Testing $service"
    Write-Host "========================================"

    Set-Location (Join-Path $root $service)

    & (Join-Path $root "mvnw.cmd") -B -DforkCount=1 -DreuseForks=false test
    $exitCode = $LASTEXITCODE

    if ($exitCode -eq 0) {
        $status = "PASS"
        Write-Host "[PASS] $service" -ForegroundColor Green
    }
    else {
        $status = "FAIL"
        Write-Host "[FAIL] $service (exit code $exitCode)" -ForegroundColor Red
    }

    $results += [PSCustomObject]@{
        Service = $service
        Result = $status
        ExitCode = $exitCode
    }

    if ($exitCode -ne 0) {
        Write-Host ""
        Write-Host "Stopping because this service failed." -ForegroundColor Yellow
        break
    }

    Set-Location $root
    Start-Sleep -Seconds 8
}

Write-Host ""
Write-Host "========== REMAINING SERVICES SUMMARY =========="
$results | Format-Table -AutoSize

Set-Location $root
