<#
.SYNOPSIS
  Roda a verificação completa do OrbitHash: compilação, ktlint, testes e cobertura mínima (Kover).
.DESCRIPTION
  Se o `java` do PATH for o JDK 25, roda gradlew.bat localmente (mais rápido).
  Senão, roda o Gradle dentro do contêiner eclipse-temurin:25-jdk, usando a pasta .gradle-docker do
  usuário como cache (separada da .gradle, que o daemon do Gradle do host mantém travada).
.EXAMPLE
  scripts\test.ps1
#>
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')

$image = 'eclipse-temurin:25-jdk'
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

Write-Host 'Relatório de cobertura: build/reports/kover/html/index.html'
