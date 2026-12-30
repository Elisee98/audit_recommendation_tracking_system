# =====================================================================
# stop-all.ps1 — stop every microservice JVM started by the scripts.
# =====================================================================
$ErrorActionPreference = "SilentlyContinue"

$names = @("eureka-server","api-gateway","auth-service","audit-service",
           "evidence-service","notification-service","report-service","ops-service")

$stopped = 0
foreach ($n in $names) {
    Get-CimInstance Win32_Process -Filter "Name = 'java.exe'" |
        Where-Object { $_.CommandLine -like "*microservices\$n\*" } |
        ForEach-Object {
            Write-Host "Stopping $n (PID $($_.ProcessId))"
            Stop-Process -Id $_.ProcessId -Force
            $stopped++
        }
}
Write-Host "Stopped $stopped process(es)."