
$ErrorActionPreference = "Continue"

$root = "E:\edupay"
$services = @(
    "order-service",
    "payment-service",
    "enrollment-service",
    "notification-service"
)

$results = @()

foreach ($service in $services) {
    Write-Host "`n====================================" -ForegroundColor Cyan
    Write-Host "Testing $service" -ForegroundColor Cyan
    Write-Host "====================================" -ForegroundColor Cyan

    Push-Location (Join-Path $root $service)

    try {
        $env:MAVEN_OPTS = "-Xms32m -Xmx192m -XX:MaxMetaspaceSize=128m -XX:+UseSerialGC"

        & (Join-Path $root "mvnw.cmd") -B -DforkCount=0 test
        $exitCode = $LASTEXITCODE

        if ($exitCode -eq 0) {
            $status = "PASS"
            Write-Host "[PASS] $service" -ForegroundColor Green
        }
        else {
            $status = "FAIL"
            Write-Host "[FAIL] $service (exit $exitCode)" -ForegroundColor Red
        }

        $results += [PSCustomObject]@{
            Service = $service
            Result = $status
            ExitCode = $exitCode
        }
    }
    catch {
        $results += [PSCustomObject]@{
            Service = $service
            Result = "ERROR"
            ExitCode = -1
        }
        Write-Host $_.Exception.Message -ForegroundColor Red
    }
    finally {
        Pop-Location
        [GC]::Collect()
        Start-Sleep -Seconds 5
    }
}

Write-Host "`n========== GROUP 2 SUMMARY ==========" -ForegroundColor Cyan
$results | Format-Table -AutoSize

$results | Export-Csv "$root\group-2-results.csv" -NoTypeInformation
