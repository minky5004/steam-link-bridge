# steam-link-bridge

📎 [Notion 정리](https://app.notion.com/p/4317b7516d7c817ab0e0f879e0953e88)

![CI](https://github.com/minky5004/steam-link-bridge/actions/workflows/build.yml/badge.svg)

> 크롬에서 연 스팀 웹 페이지를 스팀 앱으로 넘기고, 남은 탭을 정리해 주는 도구 — 크롬 확장 + Java 프로그램

같은 일을 하는 크롬 확장은 이미 있지만, 브라우저 안에서만 움직여 두 가지가 아쉬웠다. 사이트마다 '항상 허용' 을 누르기
전까지 확인창이 매번 뜨고, 스팀이 정말 실행됐는지 알 수 없어 탭을 닫아도 되는지 판단하지 못한다. 여기서는 PC 에 설치한
Java 프로그램이 스팀을 직접 실행한다(Chrome Native Messaging). 그래서 확인창이 뜨지 않고, 스팀을 띄웠다는 응답을 받은
탭만 정리한다.

## 주요 기능

- `store.steampowered.com` · `steamcommunity.com` · `help.steampowered.com` 페이지 → `steam://openurl/<주소>` — 로그인 · OpenID 경로 제외
- 새 탭은 닫기 · 링크로 온 탭은 뒤로 — 손대지 않는 경우는 호스트 실패 · 3초 무응답 · 스팀 미설치 · 응답 전 끄기 · 응답 전 다른 페이지 이동
- 새로고침 · 폼 제출 · 뒤로/앞으로 · 5초 안의 같은 주소 무시 — 한 번의 이동에 한 번의 스팀 실행
- 툴바 팝업의 켜고 끄는 체크박스 하나

## 기술 스택

| 구분 | 기술 |
|---|---|
| Host | Java 21 바이트코드 · 빌드 JDK 21 이상 (`options.release = 21` · Gradle 9.7.1 실행 범위 · 실측 Temurin 25) |
| Protocol | Chrome Native Messaging — 4바이트 길이 접두 · 64 KiB 입력 상한 · 메시지 하나에 프로세스 하나 |
| JSON | Jackson 3 (프레임워크 없음 · 직접 의존 1개) |
| Extension | Manifest V3 서비스 워커 · `webNavigation` · `storage` (번들러 없음) |
| Build · CI | Gradle 9 wrapper · GitHub Actions `ubuntu-latest` |
| Test | JUnit 6 · 프레이밍 · URL 허용 목록 · 레지스트리 출력 파싱 · 실제 스팀 실행 없는 판단 테스트 |

## 실행

전제 Windows · Chrome · Steam · JDK 21 이상 (`JAVA_HOME` 또는 PATH)

```powershell
git clone https://github.com/minky5004/steam-link-bridge.git
cd steam-link-bridge
powershell -ExecutionPolicy Bypass -File scripts\install.ps1    # 빌드 · %LOCALAPPDATA% 설치 · HKCU 등록
```

`chrome://extensions` → 개발자 모드 → 압축해제된 확장 프로그램 로드 → `extension` 폴더 — 확장 ID 는 `manifest.json` 의 `key` 로 고정

JDK 업데이트로 java 경로가 바뀐 뒤의 재설치 — `host.bat` 에 고정된 java 절대경로 · 경로가 사라진 실행기의 조용한 실패(탭은 웹 페이지 그대로)

제거.

```powershell
powershell -ExecutionPolicy Bypass -File scripts\uninstall.ps1  # 레지스트리 키 · 설치 폴더 삭제
```

크롬 확장은 대상 밖 — `chrome://extensions` 의 삭제 버튼

## 구조

```
steam-link-bridge/
├── .github/workflows/build.yml   push 마다 Gradle 빌드 · 테스트
├── extension/
│   ├── background.js             이동 감지 · 거르기 · 호스트 호출 · 탭 정리
│   └── popup.html · popup.js     켜고 끄는 체크박스
├── scripts/
│   ├── install.ps1               빌드 · 고정 내용 실행기 생성 · 크롬 등록
│   └── uninstall.ps1             등록 · 설치 폴더 삭제
└── src/main/java/io/github/minky5004/steamlinkbridge/
    ├── NativeMessaging.java      길이 접두 프레임 읽기 · 쓰기 · 상한 · 잘림 거부
    ├── SteamUrl.java             https · 세 호스트 정확 일치 허용 목록 → steam:// 주소
    ├── SteamLauncher.java        레지스트리 SteamExe 조회 · 셸 없는 ProcessBuilder 실행
    └── Main.java                 메시지 하나 → 응답 하나 · 모든 예외 → {ok:false} 응답
```

판단은 확장 · 실행은 호스트 — 신뢰할 수 없는 입력을 받는 쪽인 호스트가 URL 을 다시 검증하는 선
