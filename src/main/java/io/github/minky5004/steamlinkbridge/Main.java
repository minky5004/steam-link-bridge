package io.github.minky5004.steamlinkbridge;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** 크롬이 메시지마다 띄우는 호스트 — 메시지 하나 읽고 응답 하나 쓰고 끝. stdout 은 프로토콜 전용, 로그는 stderr. */
public final class Main {

    /** 확장은 ok:true 가 아니면 탭에 손대지 않는다 — 거절이 곧 안전한 기본값. */
    private static final byte[] REJECTED = "{\"ok\":false}".getBytes(StandardCharsets.UTF_8);

    private Main() {
    }

    public static void main(String[] args) {
        handle(System.in, System.out);
    }

    static void handle(InputStream in, OutputStream out) {
        try {
            if (NativeMessaging.read(in).isEmpty()) {
                return;
            }
        } catch (IOException e) {
            System.err.println("입력 거부: " + e.getMessage());
        }
        try {
            NativeMessaging.write(out, REJECTED);
        } catch (IOException e) {
            System.err.println("응답 실패: " + e.getMessage());
        }
    }
}
