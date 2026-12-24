# Launch the full backend with Maven's Spring Boot plugin (native local dev).
# Requires JDK 21, Maven, PostgreSQL, and local service configuration.
param(
    [int]$ServiceTimeoutSeconds = 180,
    [int]$GatewayPort = 8089
)

$ErrorActionPreference = 'Stop'
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$Microservices = Join-Path $RepoRoot 'microservices'
$JavaHomeCandidates = @(
    $env:JAVA_HOME,
    (Join-Path $env:LOCALAPPDATA 'Programs\Temurin\jdk-21')
) | Where-Object { $_ -and (Test-Path (Join-Path $_ 'bin\java.exe')) }
$JavaHome = $null
foreach ($Candidate in $JavaHomeCandidates) {
    $CandidateJava = Join-Path $Candidate 'bin\java.exe'
    $CandidateVersion = (& cmd /c "`"$CandidateJava`" -version 2>&1" | Out-String)
    if ($CandidateVersion -match 'version "21(?:\.|\")') {
        $JavaHome = $Candidate
        break
    }
}
if (-not $JavaHome) {
    throw 'JDK 21 was not found. Set JAVA_HOME to the project JDK 21 installation.'
}
$env:JAVA_HOME = $JavaHome
$env:Path = "$(Join-Path $JavaHome 'bin');$env:Path"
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
if ($MavenDetails -notmatch 'Java version:\s+21(?:\.|\s)') {
    throw "Maven must run on JDK 21. Set JAVA_HOME to the installed JDK 21. Detected Maven details: $MavenDetails"
}

$JavaDetails = (& cmd /c 'java -version 2>&1' | Out-String)
if ($JavaDetails -notmatch 'version "21(?:\.|\")') {
    throw "The java command on PATH must also use JDK 21. Put `$env:JAVA_HOME\bin first on PATH. Detected: $JavaDetails"
}

# Remove stale ARTS processes from earlier starts before binding service ports.
& (Join-Path $PSScriptRoot 'stop-all.ps1')
Start-Sleep -Seconds 2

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
    $PreviousServerPort = $env:SERVER_PORT
    try {
        if ($Name -eq 'api-gateway') {
            $env:SERVER_PORT = [string]$GatewayPort
        }
        $ServiceRunner = Join-Path $PSScriptRoot 'run-service.ps1'
        & $ServiceRunner -Service $Name
        if ($LASTEXITCODE -and $LASTEXITCODE -ne 0) {
            throw "Build or launch failed for $Name."
        }
    } finally {
        $env:SERVER_PORT = $PreviousServerPort
    }
}

function Assert-FreePort([int]$Port, [string]$ServiceName) {
    $Listener = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue |
        Select-Object -First 1
    if (-not $Listener) { return }

    $Owner = Get-Process -Id $Listener.OwningProcess -ErrorAction SilentlyContinue
    $OwnerName = if ($Owner) { $Owner.ProcessName } else { 'unknown process' }
    throw "Cannot start ${ServiceName}: port $Port is occupied by $OwnerName (PID $($Listener.OwningProcess)). Free that port and run this script again."
}

Assert-FreePort 8761 'eureka-server'
Start-BackendService 'eureka-server' $false
function Wait-ForHealthyService([string]$Name, [int]$Port) {
    $HealthUrl = "http://localhost:$Port/actuator/health"
    $Deadline = (Get-Date).AddSeconds($ServiceTimeoutSeconds)
    while ((Get-Date) -lt $Deadline) {
        try {
            $Response = Invoke-RestMethod $HealthUrl -TimeoutSec 3
            if ($Response.status -eq 'UP') {
                Write-Host "$Name is healthy at $HealthUrl"
                return
            }
        } catch {
            Start-Sleep -Seconds 2
        }
    }
    throw "$Name did not become healthy within $ServiceTimeoutSeconds seconds. Check microservices/$Name/$Name.err.log and .out.log."
}
Wait-ForHealthyService 'eureka-server' 8761

foreach ($Item in @(
    @{ Name = 'auth-service'; Port = 8082 },
    @{ Name = 'audit-service'; Port = 8083 },
    @{ Name = 'evidence-service'; Port = 8084 },
    @{ Name = 'notification-service'; Port = 8086 },
    @{ Name = 'report-service'; Port = 8087 },
    @{ Name = 'ops-service'; Port = 8088 }
)) {
    $Name = $Item.Name
    Assert-FreePort $Item.Port $Name
    Start-BackendService $Name
    Wait-ForHealthyService $Name $Item.Port
}
Assert-FreePort $GatewayPort 'api-gateway'
Start-BackendService 'api-gateway' $false
Wait-ForHealthyService 'api-gateway' $GatewayPort

Write-Host ''
Write-Host "Backend startup requested. Gateway: http://localhost:$GatewayPort; Eureka: http://localhost:8761"
Write-Host 'Use .\microservices\scripts\stop-all.ps1 to stop backend Java processes.'
