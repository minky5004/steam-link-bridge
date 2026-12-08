package io.github.minky5004.steamlinkbridge;

import java.io.IOException;
import java.lang.ProcessBuilder.Redirect;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/** 레지스트리의 SteamExe 로 스팀을 직접 띄운다 — 설치 감지와 실행이 같은 근거 · 셸 경유 없음. */
final class SteamLauncher {

    enum Result { LAUNCHED, STEAM_NOT_FOUND, LAUNCH_FAILED }

    private static final String STEAM_KEY = "HKCU\\Software\\Valve\\Steam";
    private static final String VALUE_PREFIX = "\"SteamExe\"=\"";

    private SteamLauncher() {
    }

    static Result launch(String steamUri) {
        return launch(findSteamExe(), steamUri);
    }

    static Result launch(Optional<Path> steamExe, String steamUri) {
        if (steamExe.isEmpty() || !Files.isRegularFile(steamExe.get())) {
            return Result.STEAM_NOT_FOUND;
        }
        try {
            // 출력은 버린다 — 파이프를 물고 있으면 호스트가 끝나도 스팀이 막힐 수 있음
            new ProcessBuilder(steamExe.get().toString(), steamUri)
                    .redirectOutput(Redirect.DISCARD)
                    .redirectError(Redirect.DISCARD)
                    .start();
            return Result.LAUNCHED;
        } catch (IOException e) {
            System.err.println("스팀 실행 실패: " + e.getMessage());
            return Result.LAUNCH_FAILED;
        }
    }

    /**
     * reg query 가 아니라 reg export — query 는 콘솔 코드 페이지로 쓰면서 표현 못 하는 글자를 바꿔 버린다(ö → o).
     * export 파일은 UTF-16LE 라 경로가 그대로 남는다.
     */
    static Optional<Path> findSteamExe() {
        String systemRoot = System.getenv("SystemRoot");
        if (systemRoot == null) {
            return Optional.empty();
        }
        Path export = null;
        try {
            export = Files.createTempFile("steam-link-bridge", ".reg");
            // 절대경로 — 이름만 주면 작업 폴더의 reg.exe 가 먼저 잡힐 수 있음
            Process reg = new ProcessBuilder(Path.of(systemRoot, "System32", "reg.exe").toString(),
                    "export", STEAM_KEY, export.toString(), "/y")
                    .redirectOutput(Redirect.DISCARD)
                    .redirectError(Redirect.DISCARD)
                    .start();
            if (!reg.waitFor(2, TimeUnit.SECONDS)) {
                reg.destroyForcibly();
                System.err.println("레지스트리 조회 시간 초과");
                return Optional.empty();
            }
            return reg.exitValue() == 0
                    ? parseRegExport(Files.readString(export, StandardCharsets.UTF_16))
                    : Optional.empty();
        } catch (IOException e) {
            System.err.println("레지스트리 조회 실패: " + e.getMessage());
            return Optional.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } finally {
            deleteQuietly(export);
        }
    }

    /** export 는 하위 키까지 쓴다 — 첫 키 블록의 {@code "SteamExe"="..."} 줄만 보고 .reg 이스케이프(\\ · \")를 푼다. */
    static Optional<Path> parseRegExport(String export) {
        boolean inSteamKey = false;
        for (String line : export.lines().toList()) {
            if (line.startsWith("[")) {
                if (inSteamKey) {
                    break;
                }
                inSteamKey = true;
            } else if (inSteamKey && line.startsWith(VALUE_PREFIX) && line.endsWith("\"")) {
                String value = line.substring(VALUE_PREFIX.length(), line.length() - 1).replaceAll("\\\\(.)", "$1");
                return value.isEmpty() ? Optional.empty() : toPath(value);
            }
        }
        return Optional.empty();
    }

    private static Optional<Path> toPath(String value) {
        try {
            return Optional.of(Path.of(value));
        } catch (InvalidPathException e) {
            return Optional.empty();
        }
    }

    private static void deleteQuietly(Path file) {
        if (file == null) {
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            System.err.println("임시 파일 삭제 실패: " + e.getMessage());
        }
    }
}
