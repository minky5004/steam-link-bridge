package io.github.minky5004.steamlinkbridge;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** 확장이 보낸 URL 을 스팀 앱이 여는 steam://openurl/ 주소로 — 신뢰 경계라 허용 목록에 정확히 맞는 것만. */
final class SteamUrl {

    private static final Set<String> HOSTS = Set.of(
            "store.steampowered.com", "steamcommunity.com", "help.steampowered.com");

    private SteamUrl() {
    }

    static Optional<String> toSteamUri(String raw) {
        // 공백·제어문자는 URI 가 거르기 전에 막는다 — steam.exe 인자로 넘어가는 문자열
        if (raw == null || raw.isEmpty() || raw.chars().anyMatch(c -> Character.isWhitespace(c) || Character.isISOControl(c))) {
            return Optional.empty();
        }
        URI uri;
        try {
            uri = new URI(raw);
        } catch (URISyntaxException e) {
            return Optional.empty();
        }
        boolean allowed = "https".equals(uri.getScheme())
                && uri.getRawUserInfo() == null
                && (uri.getPort() == -1 || uri.getPort() == 443)
                && uri.getHost() != null
                && HOSTS.contains(uri.getHost().toLowerCase(Locale.ROOT));
        return allowed ? Optional.of("steam://openurl/" + uri.toASCIIString()) : Optional.empty();
    }
}
