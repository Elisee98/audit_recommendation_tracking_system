# =====================================================================
# start-all.ps1 — build + start the full microservice stack (Java 17).
#
# Order: eureka-server -> gateway -> services.
# Every JVM is launched with $JAVA_HOME (JDK 17) by run-service.ps1, which also
# activates the local profile (--spring.profiles.active=local) and loads the
# gitignored application-local.properties as an external config location.
#
# Usage:
#   .\scripts\start-all.ps1                # builds and starts everything
#   .\scripts\start-all.ps1 -SkipBuild     # start only (jars must exist)
# =====================================================================
param([switch]$SkipBuild)
$ErrorActionPreference = "Stop"

$ScriptDir = $PSScriptRoot
$Order = @(
    "eureka-server",
    "auth-service",
    "audit-service",
    "evidence-service",
    "notification-service",
    "report-service",
    "ops-service",
    "api-gateway"
)

foreach ($svc in $Order) {
    Write-Host "==============================================" -ForegroundColor Cyan
    if ($SkipBuild) {
        & (Join-Path $ScriptDir "run-service.ps1") -Service $svc -SkipBuild
    } else {
        & (Join-Path $ScriptDir "run-service.ps1") -Service $svc
    }
}

Write-Host ""
Write-Host "All services launched. Check status:" -ForegroundColor Green
Write-Host "  Eureka dashboard : http://localhost:8761" -ForegroundColor Green
Write-Host "  Central logs     : .\scripts\aggregate-logs.ps1" -ForegroundColor Green
Write-Host "  Correlation search: .\scripts\search-logs.ps1 -CorrelationId <id>" -ForegroundColor Green