# 호스트를 빌드해 %LOCALAPPDATA%\steam-link-bridge 에 두고 크롬에 등록 — HKCU 만 · 관리자 권한 불필요
$ErrorActionPreference = 'Stop'

$hostName = 'io.github.minky5004.steam_link_bridge'
$extensionId = 'eagfahfhpkfpgafcgkmoehgfokedibpm'
$root = Split-Path $PSScriptRoot
$dest = Join-Path $env:LOCALAPPDATA 'steam-link-bridge'

# 데몬 없이 — 한 번 쓰고 끝나는 설치가 JVM 을 상주시키지 않게
# 5.1 은 Stop 상태에서 stderr 경고 한 줄도 오류로 던진다 — 성패는 종료 코드로만
& { $ErrorActionPreference = 'Continue'; & (Join-Path $root 'gradlew.bat') -p $root installDist --no-daemon --console=plain }
if ($LASTEXITCODE -ne 0) { throw "gradlew installDist 실패 (종료 코드 $LASTEXITCODE)" }

# gradlew.bat 과 같은 순서로 java 를 고른다 — 방금 빌드에 성공한 JDK(21 이상)를 그대로 쓰게
$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME.Trim('"') 'bin\java.exe' } else { (Get-Command java.exe).Source }
if (-not (Test-Path $java)) { throw "java.exe 없음: $java" }

# 빌드 폴더가 아니라 사본을 가리킨다 — clean · 재빌드 · 리포 이동에도 등록이 안 깨지게
# 삭제 실패는 여기서 멈춘다 — 반쯤 지운 채 진행하면 레지스트리가 없는 매니페스트를 가리킨다
if (Test-Path $dest) { Remove-Item $dest -Recurse -Force }
New-Item $dest -ItemType Directory | Out-Null
Copy-Item (Join-Path $root 'build\install\steam-link-bridge\lib') $dest -Recurse

# Gradle 시작 스크립트 대신 고정 내용 실행기 — 그 스크립트는 DEBUG 가 있으면 echo 를 stdout(프로토콜 채널)에 섞고 JAVA_OPTS 를 그대로 받는다
# cmd 는 .bat 를 OEM 코드 페이지로 읽고 % 를 변수로 · 지연 확장이 켜진 PC 에서는 ! 도 펼친다
$bat = "@echo off`r`nsetlocal DisableDelayedExpansion`r`n`"$java`" -Dstderr.encoding=UTF-8 -cp `"$dest\lib\*`" io.github.minky5004.steamlinkbridge.Main`r`n"
Set-Content (Join-Path $dest 'host.bat') $bat.Replace('%', '%%') -Encoding oem -NoNewline

$manifest = [ordered]@{
    name            = $hostName
    description     = 'steam-link-bridge host'
    path            = 'host.bat'
    type            = 'stdio'
    allowed_origins = @("chrome-extension://$extensionId/")
} | ConvertTo-Json
$manifestPath = Join-Path $dest "$hostName.json"
# BOM 없는 UTF-8 — Windows PowerShell 5.1 의 -Encoding UTF8 은 BOM 을 붙인다
[IO.File]::WriteAllText($manifestPath, $manifest)

New-Item "HKCU:\Software\Google\Chrome\NativeMessagingHosts\$hostName" -Value $manifestPath -Force | Out-Null

Write-Host "설치 완료: $dest"
Write-Host "java 고정 경로: $java — JDK 를 바꾸거나 업데이트로 경로가 바뀌면 install.ps1 재실행"
Write-Host "확장 로드: chrome://extensions → 개발자 모드 → '압축해제된 확장 프로그램 로드' → $(Join-Path $root 'extension')"
