# =====================================================================
# aggregate-logs.ps1 — central log view for the local microservices.
#
# Every service writes structured JSON logs to <service>.out.log.
# This tool tails all of them and writes a single merged, searchable
# stream annotated with service.name:
#
#   logs/central/central-YYYYMMDD.log
#
# Optional: -OutFile to change destination, -Watch to stay running.
# The output is one JSON object per line so it can also be shipped to
# Loki/Grafana can consume these logs in a separate observability deployment.
#
# Usage:
#   .\scripts\aggregate-logs.ps1            # dump current logs + watch
#   .\scripts\aggregate-logs.ps1 -Watch     # tail forever
# =====================================================================
param([switch]$Watch, [string]$OutFile)

$ErrorActionPreference = "SilentlyContinue"
$Repo      = (Resolve-Path (Join-Path $PSScriptRoot "..\..\..")).Path
$Micro     = Join-Path $Repo "microservices"
$CentralDir = Join-Path $Repo "logs\central"
New-Item -ItemType Directory -Force -Path $CentralDir | Out-Null
if (-not $OutFile) { $OutFile = Join-Path $CentralDir ("central-{0:yyyyMMdd}.log" -f (Get-Date)) }

function Get-FilterState {
    Get-ChildItem $Micro -Recurse -Filter "*.out.log" -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -ne "backend.out.log" } |
        ForEach-Object {
            $service = Split-Path $_.DirectoryName -Leaf
            "$service=$($_.Length)"
        }
}

$state = @{}
Get-ChildItem $Micro -Recurse -Filter "*.out.log" -ErrorAction SilentlyContinue |
    Where-Object { $_.Name -ne "backend.out.log" } |
    ForEach-Object {
        $service = Split-Path $_.DirectoryName -Leaf
        $state[$service] = 0
        $stream = [System.IO.File]::Open($_.FullName, [System.IO.FileMode]::Open,
                                         [System.IO.FileAccess]::Read, [System.IO.FileShare]::ReadWrite)
        $reader = New-Object System.IO.StreamReader($stream)
        # Skip content already present
        $reader.ReadToEnd() | Out-Null
        $_.BaseName -eq $null | Out-Null
        $state[$service] = $stream.Position
        $reader.Close()
    }

Write-Host "Central log: $OutFile  (Ctrl+C to stop)"

while ($true) {
    Get-ChildItem $Micro -Recurse -Filter "*.out.log" -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -ne "backend.out.log" } |
        ForEach-Object {
            $service = Split-Path $_.DirectoryName -Leaf
            $pos = if ($state.ContainsKey($service)) { $state[$service] } else { 0 }
            if ($_.Length -lt $pos) { $state[$service] = 0; $pos = 0 }
            $stream = [System.IO.File]::Open($_.FullName, [System.IO.FileMode]::Open,
                                             [System.IO.FileAccess]::Read, [System.IO.FileShare]::ReadWrite)
            $stream.Position = $pos
            $reader = New-Object System.IO.StreamReader($stream)
            while (-not $reader.EndOfStream) {
                $line = $reader.ReadLine()
                if (-not [string]::IsNullOrWhiteSpace($line)) {
                    if ($line.TrimStart().StartsWith("{")) {
                        "$($line.Trim())" | Add-Content -Path $OutFile -Encoding UTF8 -NoNewline
                        # annotate with service name if not already present
                        $combined = $line.Trim()
                        if ($combined -notmatch '"service\.name"') {
                            $combined = $combined.TrimEnd().TrimEnd('}')
                            $combined = "$combined,`"service.name`":`"$service`"}"
                        }
                        $combined | Add-Content -Path $OutFile -Encoding UTF8
                    }
                    else {
                        # non-JSON (banner, etc.) -> raw text line
                        $nano = Get-Date -Format "yyyy-MM-ddTHH:mm:ss.fffZ"
                        "{`"@timestamp`":`"$nano`",`"message`":`"$($line.Replace('"',''''))`",`"service.name`":`"$service`"}" |
                            Add-Content -Path $OutFile -Encoding UTF8
                    }
                }
            }
            $reader.Close()
            $state[$service] = $stream.Position
        }
    if (-not $Watch) { break }
    Start-Sleep -Milliseconds 1000
}

Write-Host "Aggregated logs appended to $OutFile"
Write-Host "Search: .\scripts\search-logs.ps1 -CorrelationId <id>"
