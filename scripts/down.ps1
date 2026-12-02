<#
.SYNOPSIS
  Para o OrbitHash. Os dados (volumes) são mantidos, a menos que se passe -Reset.
.EXAMPLE
  scripts\down.ps1 -Reset
#>
param([switch]$Reset)
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')

if ($Reset) {
    docker compose down --volumes
} else {
    docker compose down
}
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
