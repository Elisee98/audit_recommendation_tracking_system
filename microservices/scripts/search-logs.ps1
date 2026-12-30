# =====================================================================
# search-logs.ps1 — search the central log by correlation ID (or text).
#
# Reconstructs a full request flow across all services by correlationId:
#   .\scripts\search-logs.ps1 -CorrelationId abc-123
#   .\scripts\search-logs.ps1 -Service audit-service
#   .\scripts\search-logs.ps1 -Text "ERROR"
# =====================================================================
param(
    [string]$CorrelationId,
    [string]$Service,
    [string]$Text,
    [switch]$Raw
)

$Repo = (Resolve-Path (Join-Path $PSScriptRoot "..\..\..")).Path
$Dir = Join-Path $Repo "logs\central"
if (-not (Test-Path $Dir)) { Write-Host "No central logs yet. Run .\scripts\aggregate-logs.ps1 first."; exit 1 }

$files = Get-ChildItem $Dir -Filter "central-*.log" | Sort-Object FullName

if ($Raw) {
    foreach ($f in $files) { Get-Content $f.FullName | Where-Object { $_ -match $CorrelationId } }
    exit 0
}

$hits = 0
foreach ($f in $files) {
    Get-Content $f.FullName | ForEach-Object {
        $ok = $true
        if ($CorrelationId -and $_ -notmatch $CorrelationId) { $ok = $false }
        if ($Service -and $_ -notmatch "service\.name.:.$Service|$Service") { $ok = $false }
        if ($Text -and $_ -notmatch [regex]::Escape($Text)) { $ok = $false }
        if ($ok) {
            try {
                $o = $_ | ConvertFrom-Json
                $ts   = if ($o.'@timestamp')   { $o.'@timestamp' }   else { "-" }
                $lvl  = if ($o.'log.level' -or $o.level) { if ($o.'log.level'){$o.'log.level'}else{$o.level} } else { "-" }
                $svc  = if ($o.'service.name') { $o.'service.name' } else { "-" }
                $cid  = if ($o.correlationId)  { $o.correlationId }  else { "-" }
                $msg  = if ($o.message)        { $o.message }        else { $_ }
                $req  = ""
                if ($o.httpMethod) { $req = "{0} {1} -> {2} ({3}ms)" -f $o.httpMethod, $o.requestPath, $o.responseStatus, $o.durationMs }
                "{0,-24} {1,-5} {2,-20} cid={3,-36} {4,-40} {5}" -f $ts, $lvl, $svc, $cid, $req, $msg
                $hits++
            } catch {
                "{0,-24} RAW: {1}" -f "-", $_
            }
        }
    }
}
Write-Host ""
Write-Host "Total: $hits matching log line(s)."