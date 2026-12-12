# Start the EduPay backend services in separate PowerShell windows.
# Run from the extracted project root. Infrastructure must already be running.
$ErrorActionPreference = "Stop"
$root = $PSScriptRoot

# Load optional .env values into this PowerShell process.
$envFile = Join-Path $root ".env"
if (Test-Path $envFile) {
    Get-Content $envFile | ForEach-Object {
        $line = $_.Trim()
        if ($line -and -not $line.StartsWith("#") -and $line.Contains("=")) {
            $parts = $line.Split("=", 2)
            [Environment]::SetEnvironmentVariable($parts[0].Trim(), $parts[1].Trim(), "Process")
        }
    }
}

function Wait-ServiceHealth {
    param([string]$Name, [int]$Port, [int]$TimeoutSeconds = 120)
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        try {
            $health = Invoke-RestMethod -Uri "http://localhost:$Port/actuator/health" -TimeoutSec 3
            if ($health.status -eq "UP") {
                Write-Host "$Name health UP on port $Port" -ForegroundColor Green
                return
            }
        } catch {}
        Start-Sleep -Seconds 3
    }
    throw "$Name did not become healthy within $TimeoutSeconds seconds. Check its PowerShell window and infrastructure."
}

$services = @(
    @{ Name = "user-service"; Port = 8082 },
    @{ Name = "course-service"; Port = 8081 },
    @{ Name = "cart-service"; Port = 8083 },
    @{ Name = "order-service"; Port = 8084 },
    @{ Name = "payment-service"; Port = 8085 },
    @{ Name = "enrollment-service"; Port = 8086 },
    @{ Name = "notification-service"; Port = 8087 },
    @{ Name = "api-gateway"; Port = 8080 }
)

foreach ($service in $services) {
    $servicePath = Join-Path $root $service.Name
    $heap = if ($service.Name -in @("order-service", "payment-service")) {
        "-Xms32m -Xmx320m -XX:MaxMetaspaceSize=192m -XX:+UseSerialGC"
    } else {
        "-Xms32m -Xmx256m -XX:MaxMetaspaceSize=160m -XX:+UseSerialGC"
    }
    $command = "Set-Location '$root'; `$env:MAVEN_OPTS='$heap'; mvn -f '.\$($service.Name)\pom.xml' spring-boot:run"
    Start-Process powershell.exe -ArgumentList @("-NoExit", "-ExecutionPolicy", "Bypass", "-Command", $command)
    Write-Host "Launched $($service.Name); waiting for health..."
    Wait-ServiceHealth -Name $service.Name -Port $service.Port
}
Write-Host "All EduPay backend services report healthy."
