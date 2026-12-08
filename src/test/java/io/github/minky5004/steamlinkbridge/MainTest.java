package io.github.minky5004.steamlinkbridge;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class MainTest {

    static final byte[] REJECTED = NativeMessagingTest.frame(12, "{\"ok\":false}".getBytes(StandardCharsets.UTF_8));

    static byte[] handle(byte[] input) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Main.handle(new ByteArrayInputStream(input), out);
        return out.toByteArray();
    }

    @Test
    void 메시지에는_거절로_응답() {
        byte[] body = "{\"url\":\"https://store.steampowered.com/\"}".getBytes(StandardCharsets.UTF_8);

        assertArrayEquals(REJECTED, handle(NativeMessagingTest.frame(body.length, body)));
    }

    @Test
    void 깨진_입력에도_거절로_응답() {
        assertArrayEquals(REJECTED, handle(NativeMessagingTest.frame(NativeMessaging.MAX_MESSAGE_BYTES + 1, new byte[0])));
    }

    @Test
    void 입력이_없으면_응답하지_않음() {
        assertEquals(0, handle(new byte[0]).length);
    }
}
