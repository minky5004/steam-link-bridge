package io.github.minky5004.steamlinkbridge;

import java.io.IOException;
import java.lang.ProcessBuilder.Redirect;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Optional;

/** 레지스트리의 SteamExe 로 스팀을 직접 띄운다 — 설치 감지와 실행이 같은 근거 · 셸 경유 없음. */
final class SteamLauncher {

    enum Result { LAUNCHED, STEAM_NOT_FOUND, LAUNCH_FAILED }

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
            Process steam = new ProcessBuilder(steamExe.get().toString(), steamUri)
                    .redirectOutput(Redirect.DISCARD)
                    .redirectError(Redirect.DISCARD)
                    .start();
            steam.getOutputStream().close();
            return Result.LAUNCHED;
        } catch (IOException e) {
            System.err.println("스팀 실행 실패: " + e.getMessage());
            return Result.LAUNCH_FAILED;
        }
    }

    static Optional<Path> findSteamExe() {
        try {
            Process reg = new ProcessBuilder("reg", "query", "HKCU\\Software\\Valve\\Steam", "/v", "SteamExe")
                    .redirectError(Redirect.DISCARD)
                    .start();
            reg.getOutputStream().close();
            // reg.exe 는 콘솔 코드 페이지로 쓴다 — 한국어 Windows 에서 UTF-8 로 읽으면 한글 경로가 깨짐
            String output = new String(reg.getInputStream().readAllBytes(), Charset.forName(System.getProperty("native.encoding")));
            return reg.waitFor() == 0 ? parseRegQuery(output) : Optional.empty();
        } catch (IOException e) {
            System.err.println("레지스트리 조회 실패: " + e.getMessage());
            return Optional.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }

    /** {@code    SteamExe    REG_SZ    c:/.../steam.exe} 줄에서 경로만. */
    static Optional<Path> parseRegQuery(String output) {
        return output.lines()
                .map(String::strip)
                .filter(line -> line.startsWith("SteamExe") && line.contains("REG_SZ"))
                .map(line -> line.substring(line.indexOf("REG_SZ") + "REG_SZ".length()).strip())
                .filter(value -> !value.isEmpty())
                .findFirst()
                .flatMap(SteamLauncher::toPath);
    }

    private static Optional<Path> toPath(String value) {
        try {
            return Optional.of(Path.of(value));
        } catch (InvalidPathException e) {
            return Optional.empty();
        }
    }
}
