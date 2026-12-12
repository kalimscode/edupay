$ErrorActionPreference = "Continue"
$ports = @(8080,8081,8082,8083,8084,8085,8086,8087)
foreach ($port in $ports) {
    try {
        $result = Invoke-RestMethod -Uri "http://localhost:$port/actuator/health" -TimeoutSec 5
        Write-Host "$port : $($result.status)"
    } catch {
        Write-Host "$port : DOWN / ERROR - $($_.Exception.Message)"
    }
}
