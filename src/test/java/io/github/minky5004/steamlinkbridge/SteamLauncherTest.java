package io.github.minky5004.steamlinkbridge;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SteamLauncherTest {

    private static final String URI = "steam://openurl/https://store.steampowered.com/";

    @Test
    void 레지스트리_출력에서_SteamExe_경로() {
        String output = """

                HKEY_CURRENT_USER\\Software\\Valve\\Steam
                    SteamExe    REG_SZ    c:/program files (x86)/steam/steam.exe

                """;

        assertEquals(Optional.of(Path.of("c:/program files (x86)/steam/steam.exe")),
                SteamLauncher.parseRegQuery(output));
    }

    @Test
    void 값이_없는_출력은_empty() {
        assertEquals(Optional.empty(), SteamLauncher.parseRegQuery(""));
        assertEquals(Optional.empty(), SteamLauncher.parseRegQuery("    SteamExe    REG_SZ    "));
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
