$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
docker compose -f infrastructure/docker/docker-compose.yml up -d
