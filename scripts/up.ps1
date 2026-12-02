<#
.SYNOPSIS
  Compila as imagens e sobe o OrbitHash.
.EXAMPLE
  scripts\up.ps1 4
#>
param([int]$Workers = 2)
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')
git config core.hooksPath scripts/git-hooks 2>$null

docker compose up -d --build --scale "worker=$Workers"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host ''
Write-Host "OrbitHash no ar com $Workers workers:"
Write-Host '  Interface (gateway 1): http://localhost:8080'
Write-Host '  Interface (gateway 2): http://localhost:8081'
Write-Host '  RabbitMQ:              http://localhost:15672  (orbithash / orbithash)'
