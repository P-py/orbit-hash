<#
.SYNOPSIS
  Gera um .zip com o código-fonte versionado do commit atual (HEAD).
.DESCRIPTION
  Só entram arquivos versionados: saídas de build, dependências baixadas e alterações ainda não
  commitadas ficam de fora. Sem -Output, o arquivo se chama orbithash-<commit>.zip.
.EXAMPLE
  scripts\package-source.ps1
.EXAMPLE
  scripts\package-source.ps1 -Output C:\temp\orbithash.zip
#>
param([string]$Output)
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')

if (-not $Output) { $Output = "orbithash-$(git rev-parse --short HEAD).zip" }
git archive --format=zip --prefix=orbithash/ -o $Output HEAD
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Write-Host "Gerado: $Output"
