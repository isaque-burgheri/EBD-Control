# Publica o appscript/ na planilha: testa, envia o código e atualiza a implantação.
# Uso (na raiz do projeto):   .\publicar-script.ps1 "o que mudou"
# Pré-requisitos (uma vez): clasp instalado, `clasp login` feito, API do Apps Script ativada,
# e os arquivos .clasp.json e appscript\.implantacao (ambos fora do git; ver docs/PUBLICAR-SCRIPT.md).
param([string]$Descricao = "Atualização do script")
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

function Falhar($msg) { Write-Host "ERRO: $msg" -ForegroundColor Red; exit 1 }

if (-not (Test-Path ".clasp.json")) { Falhar ".clasp.json não encontrado (ver docs/PUBLICAR-SCRIPT.md)." }
if (-not (Test-Path "appscript\.implantacao")) { Falhar "appscript\.implantacao não encontrado (ver docs/PUBLICAR-SCRIPT.md)." }
$implantacao = (Get-Content "appscript\.implantacao" -Raw).Trim()
if ($implantacao -notmatch '^AKfycb[\w-]+$') { Falhar "appscript\.implantacao não tem um ID de implantação válido." }

Write-Host "1/4 Rodando os testes do script..." -ForegroundColor Cyan
node --test "appscript/testes/*.test.js"
if ($LASTEXITCODE -ne 0) { Falhar "Os testes falharam. Nada foi publicado." }

Write-Host "2/4 Enviando o código..." -ForegroundColor Cyan
# No Google o arquivo principal se chama EBD-Sync; aqui é Code.gs. Montar uma pasta temporária com
# os nomes certos evita criar o código em dobro (o que quebraria a planilha).
$pasta = "appscript\.publicar"
if (Test-Path $pasta) { Remove-Item $pasta -Recurse -Force }
New-Item -ItemType Directory $pasta | Out-Null
Copy-Item "appscript\Code.gs" "$pasta\EBD-Sync.gs"
Copy-Item "appscript\Diagnostico.gs" "$pasta\Diagnostico.gs"
Copy-Item "appscript\Reparo.gs" "$pasta\Reparo.gs"
Copy-Item "appscript\appsscript.json" "$pasta\appsscript.json"
clasp push --force
if ($LASTEXITCODE -ne 0) { Falhar "clasp push falhou. Nada foi publicado." }

Write-Host "3/4 Criando a versão..." -ForegroundColor Cyan
$saida = clasp version $Descricao 2>&1 | Out-String
Write-Host $saida
if ($saida -notmatch 'version (\d+)') { Falhar "Não consegui ler o número da versão criada." }
$versao = $Matches[1]

Write-Host "4/4 Atualizando a implantação (a URL não muda) para a versão $versao..." -ForegroundColor Cyan
clasp deploy --versionNumber $versao --deploymentId $implantacao --description $Descricao
if ($LASTEXITCODE -ne 0) { Falhar "clasp deploy falhou. O código foi enviado, mas a implantação NÃO foi atualizada." }

Write-Host "Pronto: implantação atualizada para a versão $versao." -ForegroundColor Green
