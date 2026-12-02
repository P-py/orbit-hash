<#
.SYNOPSIS
  Muda a quantidade de workers com o OrbitHash rodando, sem recriar os demais contêineres.
.EXAMPLE
  scripts\scale-workers.ps1 3
#>
param([Parameter(Mandatory = $true)][ValidateRange(0, 64)][int]$Workers)
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')

docker compose up -d --no-recreate --scale "worker=$Workers" worker
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Write-Host "Workers em execução: $Workers"
