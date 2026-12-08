package io.github.minky5004.steamlinkbridge;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Optional;

/** 크롬 Native Messaging 프레임: 4바이트 길이(네이티브 바이트 순서) + UTF-8 JSON 본문. */
final class NativeMessaging {

    /** 크롬은 64 MiB 까지 보내지만 받는 것은 URL 한 줄 — 길이만 믿고 큰 버퍼를 잡지 않는다. */
    static final int MAX_MESSAGE_BYTES = 64 * 1024;

    private NativeMessaging() {
    }

    /** 메시지 하나를 읽는다. 아무것도 오지 않고 닫힌 입력은 empty. */
    static Optional<byte[]> read(InputStream in) throws IOException {
        byte[] header = in.readNBytes(4);
        if (header.length == 0) {
            return Optional.empty();
        }
        if (header.length < 4) {
            throw new EOFException("길이 헤더 잘림: " + header.length + "바이트");
        }
        int length = ByteBuffer.wrap(header).order(ByteOrder.nativeOrder()).getInt();
        if (length < 0 || length > MAX_MESSAGE_BYTES) {
            throw new IOException("메시지 길이 범위 밖: " + length);
        }
        byte[] body = in.readNBytes(length);
        if (body.length < length) {
            throw new EOFException("본문 잘림: " + body.length + "/" + length + "바이트");
        }
        return Optional.of(body);
    }

    static void write(OutputStream out, byte[] message) throws IOException {
        out.write(ByteBuffer.allocate(4).order(ByteOrder.nativeOrder()).putInt(message.length).array());
        out.write(message);
        out.flush();
    }
}
