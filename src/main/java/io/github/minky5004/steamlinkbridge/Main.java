package io.github.minky5004.steamlinkbridge;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** 크롬이 메시지마다 띄우는 호스트 — 메시지 하나 읽고 응답 하나 쓰고 끝. stdout 은 프로토콜 전용, 로그는 stderr. */
public final class Main {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private Main() {
    }

    public static void main(String[] args) {
        handle(System.in, System.out, SteamLauncher::launch);
    }

    /** 확장은 ok:true 가 아니면 탭에 손대지 않는다 — 어떤 실패도 거절 응답으로 끝낸다. */
    static void handle(InputStream in, OutputStream out, Function<String, SteamLauncher.Result> launcher) {
        ObjectNode response;
        try {
            Optional<byte[]> message = NativeMessaging.read(in);
            if (message.isEmpty()) {
                return;
            }
            response = respond(message.get(), launcher);
        } catch (IOException | RuntimeException e) {
            System.err.println("입력 거부: " + e.getMessage());
            response = rejected("bad_request");
        }
        try {
            NativeMessaging.write(out, MAPPER.writeValueAsBytes(response));
        } catch (IOException e) {
            System.err.println("응답 실패: " + e.getMessage());
        }
    }

    private static ObjectNode respond(byte[] message, Function<String, SteamLauncher.Result> launcher) {
        JsonNode url = MAPPER.readTree(message).get("url");
        if (url == null || !url.isString()) {
            return rejected("bad_request");
        }
        Optional<String> steamUri = SteamUrl.toSteamUri(url.asString());
        if (steamUri.isEmpty()) {
            return rejected("invalid_url");
        }
        SteamLauncher.Result result;
        try {
            result = launcher.apply(steamUri.get());
        } catch (RuntimeException e) {
            System.err.println("스팀 실행 실패: " + e);
            result = SteamLauncher.Result.LAUNCH_FAILED;
        }
        return result == SteamLauncher.Result.LAUNCHED
                ? MAPPER.createObjectNode().put("ok", true)
                : rejected(result.name().toLowerCase(Locale.ROOT));
    }

    private static ObjectNode rejected(String reason) {
        return MAPPER.createObjectNode().put("ok", false).put("reason", reason);
    }
}
