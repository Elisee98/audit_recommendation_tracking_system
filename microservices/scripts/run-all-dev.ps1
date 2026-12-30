# Launch the full backend with Maven's Spring Boot plugin (native local dev).
# Requires JDK 21, Maven, PostgreSQL, and local service configuration.
param(
    [int]$EurekaTimeoutSeconds = 90,
    [int]$GatewayPort = 8085
)

$ErrorActionPreference = 'Stop'
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$Microservices = Join-Path $RepoRoot 'microservices'
if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    throw 'Maven was not found on PATH. Install Maven 3.9+ and open a new PowerShell window.'
}

$MavenDetails = (& mvn -version 2>&1 | Out-String)
if ($LASTEXITCODE -ne 0 -or $MavenDetails -notmatch 'Apache Maven (\d+)\.(\d+)') {
    throw "Could not read the installed Maven version: $MavenDetails"
}
$MavenMajor = [int]$Matches[1]
$MavenMinor = [int]$Matches[2]
if (($MavenMajor -lt 3) -or ($MavenMajor -eq 3 -and $MavenMinor -lt 9)) {
    throw "Maven 3.9+ is required; detected Maven $MavenMajor.$MavenMinor."
}
if ($MavenDetails -notmatch 'Java version:\s+(?:21|[2-9][0-9])') {
    throw "Maven must run on JDK 21+. Set JAVA_HOME to JDK 21. Detected Maven details: $MavenDetails"
}

# Install the shared library once so each service's standalone pom can resolve it.
Write-Host 'Installing shared rra-common module...'
Push-Location (Join-Path $Microservices 'rra-common')
try {
    & mvn -q -DskipTests install
    if ($LASTEXITCODE -ne 0) { throw 'Could not install microservices/rra-common.' }
} finally {
    Pop-Location
}

function Start-BackendService([string]$Name, [bool]$UseLocalProfile = $true) {
    $ServiceDir = Join-Path $Microservices $Name
    $OutLog = Join-Path $ServiceDir "$Name.dev.out.log"
    $ErrLog = Join-Path $ServiceDir "$Name.dev.err.log"
    $MavenArgs = if ($UseLocalProfile) {
        @('/c', 'mvn spring-boot:run -Dspring-boot.run.profiles=local')
    } else {
        @('/c', 'mvn spring-boot:run')
    }

    $PreviousAdditionalLocation = $env:SPRING_CONFIG_ADDITIONAL_LOCATION
    $PreviousServerPort = $env:SERVER_PORT
    try {
        if ($UseLocalProfile) {
            $LocalConfig = Join-Path $ServiceDir 'src\main\resources\application-local.properties'
            if (-not (Test-Path $LocalConfig)) {
                throw "Missing local config for $Name at $LocalConfig. Create it with the service database credentials and shared JWT secret."
            }
            $ResolvedLocalConfig = (Resolve-Path $LocalConfig).Path
            $LocalConfigUrl = 'file:' + $ResolvedLocalConfig.Replace([char]92, [char]47)
            $env:SPRING_CONFIG_ADDITIONAL_LOCATION = $LocalConfigUrl
        }
        if ($Name -eq 'api-gateway') {
            $env:SERVER_PORT = [string]$GatewayPort
        }

        $Process = Start-Process -FilePath 'cmd.exe' -ArgumentList $MavenArgs `
            -WorkingDirectory $ServiceDir -WindowStyle Hidden -PassThru `
            -RedirectStandardOutput $OutLog -RedirectStandardError $ErrLog
    } finally {
        $env:SPRING_CONFIG_ADDITIONAL_LOCATION = $PreviousAdditionalLocation
        $env:SERVER_PORT = $PreviousServerPort
    }
    Write-Host "Started $Name (launcher PID $($Process.Id)); logs: $OutLog"
}

Start-BackendService 'eureka-server' $false
$Deadline = (Get-Date).AddSeconds($EurekaTimeoutSeconds)
$EurekaReady = $false
while ((Get-Date) -lt $Deadline) {
    try {
        $null = Invoke-WebRequest 'http://localhost:8761/actuator/health' -UseBasicParsing -TimeoutSec 2
        $EurekaReady = $true
        break
    } catch {
        Start-Sleep -Seconds 2
    }
}
if (-not $EurekaReady) {
    throw "Eureka did not become healthy within $EurekaTimeoutSeconds seconds. Check its dev logs under microservices/eureka-server/."
}

foreach ($Name in @('auth-service', 'audit-service', 'evidence-service', 'notification-service', 'report-service', 'ops-service')) {
    Start-BackendService $Name
    Start-Sleep -Seconds 2
}
Start-BackendService 'api-gateway' $false

Write-Host ''
Write-Host "Backend startup requested. Gateway: http://localhost:$GatewayPort; Eureka: http://localhost:8761"
Write-Host 'Use .\microservices\scripts\stop-all.ps1 to stop backend Java processes.'
