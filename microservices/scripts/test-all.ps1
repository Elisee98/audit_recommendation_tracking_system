# Run the same test contract locally that CI runs for every microservice.
$ErrorActionPreference = "Stop"

$JavaHomeCandidates = @(
    $env:JAVA_HOME,
    (Join-Path $env:LOCALAPPDATA 'Programs\Temurin\jdk-21')
) | Where-Object { $_ -and (Test-Path (Join-Path $_ 'bin\java.exe')) }
$Java21Home = $null
foreach ($Candidate in $JavaHomeCandidates) {
    $CandidateJava = Join-Path $Candidate 'bin\java.exe'
    $CandidateVersion = (& cmd /c "`"$CandidateJava`" -version 2>&1" | Out-String)
    if ($CandidateVersion -match 'version "21(?:\.|\")') {
        $Java21Home = $Candidate
        break
    }
}
if (-not $Java21Home) {
    throw 'JDK 21 was not found. Set JAVA_HOME to the installed JDK 21 directory.'
}
$env:JAVA_HOME = $Java21Home
$env:Path = "$(Join-Path $env:JAVA_HOME 'bin');$env:Path"

$Root = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$CommonPom = Join-Path $Root 'rra-common\pom.xml'
Write-Host 'Installing rra-common before service tests ...' -ForegroundColor Cyan
& mvn -q -f $CommonPom install -DskipTests
if ($LASTEXITCODE -ne 0) {
    throw 'Could not install rra-common before running microservice tests.'
}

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
