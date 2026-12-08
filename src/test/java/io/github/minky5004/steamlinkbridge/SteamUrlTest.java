package io.github.minky5004.steamlinkbridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class SteamUrlTest {

    @ParameterizedTest
    @CsvSource({
        "https://store.steampowered.com/app/620/, steam://openurl/https://store.steampowered.com/app/620/",
        "https://steamcommunity.com/id/x?l=koreana#top, steam://openurl/https://steamcommunity.com/id/x?l=koreana#top",
        "https://help.steampowered.com/, steam://openurl/https://help.steampowered.com/",
        "https://STORE.SteamPowered.com/, steam://openurl/https://STORE.SteamPowered.com/",
        "https://store.steampowered.com:443/, steam://openurl/https://store.steampowered.com:443/",
        "https://store.steampowered.com/search/?term=a%20b, steam://openurl/https://store.steampowered.com/search/?term=a%20b",
        "https://steamcommunity.com/market/search?category_730_Type[]=tag_CSGO_Type_Pistol, steam://openurl/https://steamcommunity.com/market/search?category_730_Type%5B%5D=tag_CSGO_Type_Pistol",
        "https://store.steampowered.com/search/?term=100%&x={a|b}^`\\, steam://openurl/https://store.steampowered.com/search/?term=100%25&x=%7Ba%7Cb%7D%5E%60%5C",
    })
    void 허용_도메인은_steam_주소로(String raw, String expected) {
        assertEquals(Optional.of(expected), SteamUrl.toSteamUri(raw));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
        "https://example.com/",
        "http://store.steampowered.com/",
        "javascript:alert(1)",
        "file:///C:/Windows/",
        "steam://openurl/https://store.steampowered.com/",
        "https://store.steampowered.com/\n-shutdown",
        "https://store.steampowered.com/\t",
        "https://store.steampowered.com/ -shutdown",
        "https://store.steampowered.com.evil.com/",
        "https://evilsteampowered.com/",
        "https://user@store.steampowered.com/",
        "https://store.steampowered.com@evil.com/",
        "https://store.steampowered.com:8443/",
        "https://store.steampowered.com./",
        "https://[::1]/",
        "https:store.steampowered.com",
        "https://store.steampowered.com/\"-shutdown",
    })
    void 그_밖은_거부(String raw) {
        assertTrue(SteamUrl.toSteamUri(raw).isEmpty());
    }
}
