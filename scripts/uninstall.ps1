# install.ps1 이 만든 레지스트리 키와 폴더 제거 — 확장은 chrome://extensions 에서 직접 삭제
$ErrorActionPreference = 'Stop'

$key = 'HKCU:\Software\Google\Chrome\NativeMessagingHosts\io.github.minky5004.steam_link_bridge'
$dest = Join-Path $env:LOCALAPPDATA 'steam-link-bridge'

if (Test-Path $key) { Remove-Item $key -Recurse }
if (Test-Path $dest) { Remove-Item $dest -Recurse -Force }

Write-Host '제거 완료'
