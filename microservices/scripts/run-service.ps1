# =====================================================================
# run-service.ps1 — start ONE microservice jar using the JDK 21 runtime.
#
# Why this exists:
#   * mvn uses JAVA_HOME (JDK 21) so builds target Java 21 bytecode.
#   * A bare `java` on PATH may resolve to an old JRE (e.g. Java 8),
#     which throws UnsupportedClassVersionError when running the jar.
#   * This script ALWAYS launches with $JAVA_HOME\bin\java.exe and fails
#     loudly if JAVA_HOME is missing or is not Java 21.
#
# Local dev configuration:
#   application-local.properties is gitignored and NOT packaged into the jar, so the
#   JVM is always started with --spring.profiles.active=local and, when that file
#   exists, --spring.config.additional-location pointing at it.
#
# Usage:
#   .\scripts\run-service.ps1 -Service audit-service
#   .\scripts\run-service.ps1 -Service api-gateway -SkipBuild
# =====================================================================
param(
    [Parameter(Mandatory = $true)][string]$Service,
    [switch]$SkipBuild,
    [string]$JavaHome = $env:JAVA_HOME
)
$ErrorActionPreference = "Stop"

$Repo  = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
$Root  = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
$ServiceDir = Join-Path $Repo "microservices\$Service"

# ---- 1. Resolve the required Java 21 runtime ------------------------
$JavaHomeCandidates = @(
    $JavaHome,
    (Join-Path $env:LOCALAPPDATA 'Programs\Temurin\jdk-21')
) | Where-Object { $_ -and (Test-Path (Join-Path $_ 'bin\java.exe')) }
$ResolvedJavaHome = $null
foreach ($Candidate in $JavaHomeCandidates) {
    $CandidateJava = Join-Path $Candidate 'bin\java.exe'
    $CandidateVersion = (& cmd /c "`"$CandidateJava`" -version 2>&1" | Out-String)
    if ($CandidateVersion -match 'version "21(?:\.|\")') {
        $ResolvedJavaHome = $Candidate
        break
    }
}
if (-not $ResolvedJavaHome) {
    throw "JAVA_HOME is not set (or invalid). Set JAVA_HOME to a JDK 21 installation, e.g. `"C:\Program Files\Java\jdk-21`"."
}
$JavaHome = $ResolvedJavaHome
$env:JAVA_HOME = $JavaHome
$env:Path = "$(Join-Path $JavaHome 'bin');$env:Path"
$javaExe = Join-Path $JavaHome "bin\java.exe"
$javaVerOutput = & cmd /c "`"$javaExe`" -version 2>&1"
$javaVerLine = ($javaVerOutput | Select-String 'version' | Select-Object -First 1).ToString()
$javaMajor = 0
if ($javaVerLine -match 'version "(?:1\.)?(\d+)') { $javaMajor = [int]$Matches[1] }
if ($javaMajor -ne 21) {
    throw "JAVA_HOME points to Java $javaMajor but this project requires JDK 21 (`"$javaExe`"). Please set JAVA_HOME to a JDK 21 installation."
}
Write-Host "[run-service] Using $javaExe ($javaVerLine)" -ForegroundColor Green


# ---- 2. Stop any already-running instance of this service -----------
Get-CimInstance Win32_Process -Filter "Name = 'java.exe'" -ErrorAction SilentlyContinue |
    Where-Object { $_.CommandLine -like "*$ServiceDir*" -or $_.CommandLine -like "*$Service\target*" } |
    ForEach-Object { Write-Host "[run-service] Stopping existing PID $($_.ProcessId)"; Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
Start-Sleep -Seconds 2
# ---- 3. Build (unless skipped) --------------------------------------
if (-not $SkipBuild) {
    Write-Host "[run-service] Building $Service ..."
    Push-Location $ServiceDir
    try {
        mvn -q -DskipTests package
        if ($LASTEXITCODE -ne 0) { throw "Maven build failed for $Service" }
    } finally {
        Pop-Location
    }
}

$jar = Get-ChildItem (Join-Path $ServiceDir "target") -Filter "*.jar" -ErrorAction SilentlyContinue |
       Where-Object { $_.Name -notmatch "\.original|plain" } |
       Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $jar) { throw "No jar found for $Service in $ServiceDir\target" }


# ---- 4. Launch detached with redirected JSON logs -------------------
$outLog = Join-Path $ServiceDir "$Service.out.log"
$errLog = Join-Path $ServiceDir "$Service.err.log"
Remove-Item $outLog -Force -ErrorAction SilentlyContinue
Remove-Item $errLog -Force -ErrorAction SilentlyContinue
Write-Host "[run-service] Starting $Service -> stdout: $outLog"

# Local dev config is NOT inside the jar (see the pom <resources> block): activate the
# local profile explicitly and load the gitignored secrets file as an external
# config location when present (eureka-server / api-gateway have no secrets file).
$javaArgs = @(
    "-jar", "`"$($jar.FullName)`"",
    "--spring.profiles.active=local"
)
$localSecrets = Join-Path $ServiceDir "src\main\resources\application-local.properties"
if (Test-Path $localSecrets) {
    $javaArgs += "--spring.config.additional-location=`"file:$($localSecrets.Replace([char]92, [char]47))`""
}
Write-Host "[run-service] Launch args: $javaArgs"

Start-Process $javaExe `
    -ArgumentList $javaArgs `
    -WorkingDirectory $ServiceDir `
    -WindowStyle Hidden `
    -RedirectStandardOutput $outLog `
    -RedirectStandardError  $errLog
Write-Host "[run-service] $Service started via $javaExe" -ForegroundColor Green
