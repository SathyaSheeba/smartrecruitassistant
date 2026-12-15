# Rebuild full-design PNG images on Windows.
# Requires Google Chrome for Windows.

$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
Set-Location $Root

python docs\architecture\source\full_design_diagrams.py

$Chrome = Join-Path ${env:ProgramFiles} "Google\Chrome\Application\chrome.exe"
if (-not (Test-Path $Chrome)) {
  $Chrome = Join-Path ${env:ProgramFiles(x86)} "Google\Chrome\Application\chrome.exe"
}
if (-not (Test-Path $Chrome)) {
  Write-Error "Google Chrome for Windows was not found."
}

$ImageDir = Join-Path $Root "docs\architecture\images"
New-Item -ItemType Directory -Force -Path $ImageDir | Out-Null

Get-ChildItem "docs\architecture\source\full-design\*.html" | ForEach-Object {
  $name = $_.BaseName
  $out = Join-Path $ImageDir "$name.png"
  $uri = "file:///" + ($_.FullName -replace "\\", "/")
  & $Chrome --headless --disable-gpu --hide-scrollbars --window-size=1920,1280 --screenshot="$out" $uri
}

Get-ChildItem $ImageDir | Format-Table Name, Length
