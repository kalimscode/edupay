$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
docker compose -f infrastructure/docker/docker-compose.yml down
Write-Host "Infrastructure stopped. Persistent volumes were kept."
