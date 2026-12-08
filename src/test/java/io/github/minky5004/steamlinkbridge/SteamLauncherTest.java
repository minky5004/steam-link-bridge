package io.github.minky5004.steamlinkbridge;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SteamLauncherTest {

    private static final String URI = "steam://openurl/https://store.steampowered.com/";

    @Test
    void export_파일에서_SteamExe_경로() {
        String export = """
                Windows Registry Editor Version 5.00

                [HKEY_CURRENT_USER\\Software\\Valve\\Steam]
                "AutoLoginUser"="someone"
                "SteamExe"="c:/program files (x86)/steam/steam.exe"

                [HKEY_CURRENT_USER\\Software\\Valve\\Steam\\Apps]

                """;

        assertEquals(Optional.of(Path.of("c:/program files (x86)/steam/steam.exe")),
                SteamLauncher.parseRegExport(export));
    }

    @Test
    void 이스케이프와_비ASCII_경로를_그대로() {
        String export = """
                [HKEY_CURRENT_USER\\Software\\Valve\\Steam]
                "SteamExe"="D:\\\\Games\\\\Jörg 스팀\\\\steam.exe"
                """;

        assertEquals(Optional.of(Path.of("D:\\Games\\Jörg 스팀\\steam.exe")), SteamLauncher.parseRegExport(export));
    }

    @Test
    void 하위_키의_같은_이름_값은_무시() {
        String export = """
                [HKEY_CURRENT_USER\\Software\\Valve\\Steam]
                "SourceModInstallPath"="c:\\\\steam"

                [HKEY_CURRENT_USER\\Software\\Valve\\Steam\\Other]
                "SteamExe"="c:/elsewhere/steam.exe"
                """;

        assertEquals(Optional.empty(), SteamLauncher.parseRegExport(export));
    }

    @Test
    void 값이_없거나_비면_empty() {
        assertEquals(Optional.empty(), SteamLauncher.parseRegExport(""));
        assertEquals(Optional.empty(), SteamLauncher.parseRegExport("[HKEY_CURRENT_USER\\Software\\Valve\\Steam]\n\"SteamExe\"=\"\"\n"));
    }

    @Test
    void SteamExe가_없으면_실행하지_않음() {
        assertEquals(SteamLauncher.Result.STEAM_NOT_FOUND, SteamLauncher.launch(Optional.empty(), URI));
    }

    @Test
    void 파일이_없으면_실행하지_않음(@TempDir Path dir) {
        assertEquals(SteamLauncher.Result.STEAM_NOT_FOUND,
                SteamLauncher.launch(Optional.of(dir.resolve("steam.exe")), URI));
    }
}
