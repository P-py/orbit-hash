<#
.SYNOPSIS
  Roda a verificação completa do OrbitHash: no backend, compilação, ktlint, testes e cobertura mínima
  (Kover); na interface (web/), tipos, ESLint, testes e cobertura mínima (Vitest).
.DESCRIPTION
  Se o `java` do PATH for o JDK 25, roda gradlew.bat localmente (mais rápido).
  Senão, roda o Gradle dentro do contêiner eclipse-temurin:25-jdk, usando a pasta .gradle-docker do
  usuário como cache (separada da .gradle, que o daemon do Gradle do host mantém travada).
  A interface usa o Node 24 do PATH ou o contêiner node:24-bookworm-slim, com a pasta .npm-docker do
  usuário como cache. As dependências só são reinstaladas quando o package-lock.json muda. Não misture
  as duas formas na mesma cópia do repositório: o node_modules instalado no contêiner é de Linux.
.EXAMPLE
  scripts\test.ps1
#>
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')

$image = 'eclipse-temurin:25-jdk'
$nodeImage = 'node:24-bookworm-slim'
$tasks = @('check', 'koverHtmlReport')

# "java -version" escreve no stderr; no Windows PowerShell isso vira erro se a preferência for 'Stop'.
$javaVersion = ''
if (Get-Command java -ErrorAction SilentlyContinue) {
    $ErrorActionPreference = 'Continue'
    $javaVersion = (& java -version 2>&1 | Out-String)
    $ErrorActionPreference = 'Stop'
}

if ($javaVersion -match 'version "25') {
    & .\gradlew.bat @tasks
} else {
    Write-Host "JDK 25 não encontrado no PATH; rodando o Gradle no contêiner $image."
    $gradleHome = Join-Path $HOME '.gradle-docker'
    New-Item -ItemType Directory -Force -Path $gradleHome | Out-Null
    docker run --rm `
        -e GRADLE_USER_HOME=/gradle-home `
        -v "$((Get-Location).Path):/workspace" `
        -v "${gradleHome}:/gradle-home" `
        -w /workspace `
        $image ./gradlew --no-daemon @tasks
}
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$webCheck = '{ [ node_modules/.package-lock.json -nt package-lock.json ] || npm ci --no-audit --no-fund; } && npm run check'
$nodeVersion = ''
if (Get-Command node -ErrorAction SilentlyContinue) { $nodeVersion = (& node --version) }

if ($nodeVersion -match '^v24\.') {
    Push-Location web
    try {
        $lock = Join-Path 'node_modules' '.package-lock.json'
        if (-not (Test-Path $lock) -or (Get-Item $lock).LastWriteTime -lt (Get-Item 'package-lock.json').LastWriteTime) {
            & npm ci --no-audit --no-fund
            if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
        }
        & npm run check
        if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    } finally {
        Pop-Location
    }
} else {
    Write-Host "Node 24 não encontrado no PATH; rodando as verificações da interface no contêiner $nodeImage."
    $npmCache = Join-Path $HOME '.npm-docker'
    New-Item -ItemType Directory -Force -Path $npmCache | Out-Null
    docker run --rm `
        -e HOME=/tmp `
        -e npm_config_cache=/npm-cache `
        -v "$((Get-Location).Path)/web:/web" `
        -v "${npmCache}:/npm-cache" `
        -w /web `
        $nodeImage sh -c $webCheck
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

Write-Host 'Relatório de cobertura: build/reports/kover/html/index.html'
Write-Host 'Cobertura da interface: web/coverage/index.html'
