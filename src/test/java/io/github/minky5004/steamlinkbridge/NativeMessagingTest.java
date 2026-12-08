package io.github.minky5004.steamlinkbridge;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class NativeMessagingTest {

    static byte[] frame(int length, byte[] body) {
        return ByteBuffer.allocate(4 + body.length).order(ByteOrder.nativeOrder())
                .putInt(length).put(body).array();
    }

    @Test
    void 쓴_메시지를_그대로_읽는다() throws IOException {
        byte[] message = "{\"url\":\"https://store.steampowered.com/\"}".getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        NativeMessaging.write(out, message);

        assertArrayEquals(message, NativeMessaging.read(new ByteArrayInputStream(out.toByteArray())).orElseThrow());
    }

    @Test
    void 길이_헤더는_네이티브_바이트_순서다() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        NativeMessaging.write(out, new byte[] {'{', '}'});

        assertArrayEquals(frame(2, new byte[] {'{', '}'}), out.toByteArray());
    }

    @Test
    void 빈_입력은_메시지_없음() throws IOException {
        assertTrue(NativeMessaging.read(new ByteArrayInputStream(new byte[0])).isEmpty());
    }

    @Test
    void 길이_헤더가_잘리면_거부() {
        assertThrows(EOFException.class, () -> NativeMessaging.read(new ByteArrayInputStream(new byte[] {1, 0})));
    }

    @Test
    void 본문이_길이보다_짧으면_거부() {
        byte[] truncated = frame(10, new byte[] {'{', '}'});

        assertThrows(EOFException.class, () -> NativeMessaging.read(new ByteArrayInputStream(truncated)));
    }

    @Test
    void 상한을_넘는_길이는_본문을_읽기_전에_거부() {
        byte[] oversize = frame(NativeMessaging.MAX_MESSAGE_BYTES + 1, new byte[0]);

        IOException e = assertThrows(IOException.class,
                () -> NativeMessaging.read(new ByteArrayInputStream(oversize)));
        assertEquals(IOException.class, e.getClass());
    }

    @Test
    void 음수_길이는_거부() {
        byte[] negative = frame(-1, new byte[0]);

        assertThrows(IOException.class, () -> NativeMessaging.read(new ByteArrayInputStream(negative)));
    }
}
