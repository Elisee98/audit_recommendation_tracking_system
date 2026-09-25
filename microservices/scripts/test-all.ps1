# Run the same test contract locally that CI runs for every microservice.
$ErrorActionPreference = "Stop"

$Root = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$Services = @(
    "eureka-server",
    "api-gateway",
    "auth-service",
    "audit-service",
    "evidence-service",
    "notification-service",
    "report-service",
    "ops-service"
)

foreach ($service in $Services) {
    $pom = Join-Path $Root "$service\pom.xml"
    Write-Host "Testing $service ..." -ForegroundColor Cyan
    & mvn -q -f $pom test
    if ($LASTEXITCODE -ne 0) {
        throw "Tests failed for $service"
    }
}

Write-Host "All microservice tests passed." -ForegroundColor Green
