$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
Write-Host "Building and testing all EduPay backend modules..."
.\mvnw.cmd -B verify
