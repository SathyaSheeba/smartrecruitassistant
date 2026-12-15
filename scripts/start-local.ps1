# SmartRecruitAssistant Windows start script
# Run from the project root in PowerShell:
#   .\scripts\start-local.ps1

$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
$LogDir = Join-Path $Root ".local-run"
New-Item -ItemType Directory -Force -Path $LogDir | Out-Null

function Test-PortInUse([int]$Port) {
  return [bool](Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue)
}

function Choose-Port([int]$Preferred, [int]$Fallback) {
  if (Test-PortInUse $Preferred) { return $Fallback }
  return $Preferred
}

function Require-Command([string]$Name, [string]$Hint) {
  if (-not (Get-Command $Name -ErrorAction SilentlyContinue)) {
    Write-Error "$Name is required. $Hint"
  }
}

Require-Command "mysql" "Install MySQL 8 for Windows and add mysql.exe to PATH."
Require-Command "mvn" "Install Maven and add it to PATH."
Require-Command "npm" "Install Node.js 20+ for Windows and add npm to PATH."

Write-Host "Preparing MySQL database smart_recruit_assistant..."
mysql -uroot -e "CREATE DATABASE IF NOT EXISTS smart_recruit_assistant CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
try {
  mysql -uroot -e "CREATE USER IF NOT EXISTS 'smartrecruit'@'localhost' IDENTIFIED BY 'smartrecruit';"
} catch {}
try {
  mysql -uroot -e "GRANT ALL PRIVILEGES ON smart_recruit_assistant.* TO 'smartrecruit'@'localhost'; FLUSH PRIVILEGES;"
} catch {}

$ApiPort = Choose-Port 8080 8088
$UiPort = Choose-Port 5173 5174

if (Test-PortInUse $ApiPort) {
  Write-Error "API port $ApiPort is already in use. Stop that process, then run this script again."
}
if (Test-PortInUse $UiPort) {
  Write-Error "UI port $UiPort is already in use. Stop that process, then run this script again."
}

$BackendLog = Join-Path $LogDir "backend.log"
$FrontendLog = Join-Path $LogDir "frontend.log"

Write-Host "Starting backend API from $Root\backend on port $ApiPort..."
$Backend = Start-Process -FilePath "mvn" `
  -ArgumentList @("-q", "spring-boot:run", "-Dspring-boot.run.arguments=--server.port=$ApiPort") `
  -WorkingDirectory (Join-Path $Root "backend") `
  -RedirectStandardOutput $BackendLog `
  -RedirectStandardError $BackendLog `
  -PassThru `
  -NoNewWindow

Write-Host "Starting UI from $Root\frontend on port $UiPort..."
$FrontendDir = Join-Path $Root "frontend"
if (-not (Test-Path (Join-Path $FrontendDir "node_modules"))) {
  Push-Location $FrontendDir
  npm install
  Pop-Location
}

$Frontend = Start-Process -FilePath "cmd.exe" `
  -ArgumentList @(
    "/c",
    "set API_PROXY=http://localhost:$ApiPort&& npm run dev -- --port $UiPort --strictPort --host 127.0.0.1"
  ) `
  -WorkingDirectory $FrontendDir `
  -RedirectStandardOutput $FrontendLog `
  -RedirectStandardError $FrontendLog `
  -PassThru `
  -NoNewWindow

Write-Host "Waiting for the API and UI to become ready..."
$ready = $false
for ($i = 0; $i -lt 90; $i++) {
  $apiReady = $false
  $uiReady = $false
  try {
    Invoke-WebRequest -UseBasicParsing "http://localhost:$ApiPort/swagger-ui.html" -TimeoutSec 2 | Out-Null
    $apiReady = $true
  } catch {}
  try {
    Invoke-WebRequest -UseBasicParsing "http://localhost:$UiPort/" -TimeoutSec 2 | Out-Null
    $uiReady = $true
  } catch {}
  if ($apiReady -and $uiReady) {
    $ready = $true
    break
  }
  Start-Sleep -Seconds 2
}

Write-Host ""
Write-Host "SmartRecruitAssistant is ready on Windows."
Write-Host ""
Write-Host "UI folder:       $Root\frontend"
Write-Host "Backend folder:  $Root\backend"
Write-Host ""
Write-Host "Open the UI:     http://localhost:$UiPort"
Write-Host "Open the API:    http://localhost:$ApiPort/api/v1"
Write-Host "Swagger:         http://localhost:$ApiPort/swagger-ui.html"
Write-Host "Architecture:    http://localhost:$UiPort/architecture"
Write-Host ""
Write-Host "Demo login:      alea@smartrecruit.local / Password123!"
Write-Host ""
Write-Host "Logs:"
Write-Host "  $BackendLog"
Write-Host "  $FrontendLog"
Write-Host ""
Write-Host "Press Ctrl+C to stop both servers."

try {
  while ($true) {
    if ($Backend.HasExited -or $Frontend.HasExited) {
      break
    }
    Start-Sleep -Seconds 2
  }
} finally {
  if (-not $Backend.HasExited) { Stop-Process -Id $Backend.Id -Force -ErrorAction SilentlyContinue }
  if (-not $Frontend.HasExited) { Stop-Process -Id $Frontend.Id -Force -ErrorAction SilentlyContinue }
}
