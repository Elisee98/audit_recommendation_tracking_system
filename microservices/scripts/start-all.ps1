# Compatibility entry point for the supported native backend launcher.
param(
    [int]$ServiceTimeoutSeconds = 180,
    [int]$GatewayPort = 8089
)

$ErrorActionPreference = 'Stop'
$Launcher = Join-Path $PSScriptRoot 'run-all-dev.ps1'
& $Launcher -ServiceTimeoutSeconds $ServiceTimeoutSeconds -GatewayPort $GatewayPort
