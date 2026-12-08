package io.github.minky5004.steamlinkbridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MainTest {

    private final List<String> launched = new ArrayList<>();
    private SteamLauncher.Result launchResult = SteamLauncher.Result.LAUNCHED;

    private byte[] handle(byte[] input) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Main.handle(new ByteArrayInputStream(input), out, uri -> {
            launched.add(uri);
            return launchResult;
        });
        return out.toByteArray();
    }

    private String respond(String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        byte[] response = handle(NativeMessagingTest.frame(body.length, body));
        return new String(NativeMessaging.read(new ByteArrayInputStream(response)).orElseThrow(), StandardCharsets.UTF_8);
    }

    @Test
    void 허용_URL은_스팀으로_열고_ok() throws IOException {
        String response = respond("{\"url\":\"https://store.steampowered.com/app/620/\"}");

        assertEquals(List.of("steam://openurl/https://store.steampowered.com/app/620/"), launched);
        assertEquals("{\"ok\":true}", response);
    }

    @Test
    void 거부_URL은_런처까지_가지_않음() throws IOException {
        String response = respond("{\"url\":\"https://example.com/\"}");

        assertTrue(launched.isEmpty());
        assertEquals("{\"ok\":false,\"reason\":\"invalid_url\"}", response);
    }

    @Test
    void 런처_실패_사유를_그대로_응답() throws IOException {
        launchResult = SteamLauncher.Result.STEAM_NOT_FOUND;

        String response = respond("{\"url\":\"https://store.steampowered.com/\"}");

        assertEquals("{\"ok\":false,\"reason\":\"steam_not_found\"}", response);
    }

    @Test
    void 런처_예외는_실행_실패로_응답() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] body = "{\"url\":\"https://store.steampowered.com/\"}".getBytes(StandardCharsets.UTF_8);
        Main.handle(new ByteArrayInputStream(NativeMessagingTest.frame(body.length, body)), out, uri -> {
            throw new IllegalStateException("boom");
        });
        String response = new String(NativeMessaging.read(new ByteArrayInputStream(out.toByteArray())).orElseThrow(), StandardCharsets.UTF_8);

        assertEquals("{\"ok\":false,\"reason\":\"launch_failed\"}", response);
    }

    @Test
    void 형식이_틀린_메시지는_거절() throws IOException {
        for (String json : List.of("not json", "[]", "{}", "{\"url\":1}", "{\"url\":{}}")) {
            assertEquals("{\"ok\":false,\"reason\":\"bad_request\"}", respond(json), json);
        }
        assertTrue(launched.isEmpty());
    }

    @Test
    void 깨진_프레임에도_거절로_응답() throws IOException {
        byte[] response = handle(NativeMessagingTest.frame(NativeMessaging.MAX_MESSAGE_BYTES + 1, new byte[0]));

        byte[] body = NativeMessaging.read(new ByteArrayInputStream(response)).orElseThrow();
        assertEquals("{\"ok\":false,\"reason\":\"bad_request\"}", new String(body, StandardCharsets.UTF_8));
    }

    @Test
    void 입력이_없으면_응답하지_않음() {
        assertEquals(0, handle(new byte[0]).length);
    }
}
