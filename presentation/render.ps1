# Renderiza a apresentação no Docker e gera um HTML navegável pelo teclado, sem dependências externas.
#
# Uso: presentation\render.ps1 [-Quality l|m|h]   (480p, 720p ou 1080p; padrão: m)
#
# Exemplos:
#   presentation\render.ps1
#   presentation\render.ps1 -Quality h
#
# Resultado: presentation\dist\orbithash.html (abra no navegador; setas avançam e voltam).
param([ValidateSet('l', 'm', 'h')][string]$Quality = 'm')
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

$scenes = @('Opening', 'Architecture', 'ConsistentHashing', 'TickBarrier', 'Failures', 'CommandOrder', 'SpatialHash', 'Closing')
$image = 'orbithash/presentation:local'

docker build -q -t $image . | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'Falha ao construir a imagem da apresentação.' }

function Invoke-Manim([string[]]$Arguments) {
    docker run --rm -e HOME=/tmp -v "${PWD}:/work" -w /work $image @Arguments
    if ($LASTEXITCODE -ne 0) { throw "Falha em: $($Arguments -join ' ')" }
}

Invoke-Manim (@('manim-slides', 'render', "-q$Quality", 'scenes/presentation.py') + $scenes)
New-Item -ItemType Directory -Force dist | Out-Null
Invoke-Manim (@('manim-slides', 'convert', '--to', 'html', '--one-file', '--offline') + $scenes + @('dist/orbithash.html'))
Write-Host 'Gerado: presentation\dist\orbithash.html'
