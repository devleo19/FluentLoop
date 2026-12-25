package com.example.voice;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.zip.Deflater;
import android.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Builds an Agora "007" RTC token on the device.
 * TESTING ONLY: the app certificate ships inside the APK. Move this to a server before launch.
 */
public final class AgoraToken {
    private AgoraToken() {}

    public static String build(String appId, String certificate, String channel, int lifetimeSeconds)
            throws Exception {
        int issuedAt = (int) (System.currentTimeMillis() / 1000);
        int salt = 1 + new SecureRandom().nextInt(99999998);

        ByteArrayOutputStream info = new ByteArrayOutputStream();
        string(info, appId.getBytes(StandardCharsets.UTF_8));
        uint32(info, issuedAt);
        uint32(info, lifetimeSeconds);
        uint32(info, salt);
        uint16(info, 1);               // one service
        uint16(info, 1);               // RTC
        uint16(info, 2);               // two privileges
        uint16(info, 1);               // join channel
        uint32(info, lifetimeSeconds);
        uint16(info, 2);               // publish audio
        uint32(info, lifetimeSeconds);
        string(info, channel.getBytes(StandardCharsets.UTF_8));
        string(info, new byte[0]);     // any uid
        byte[] signingInfo = info.toByteArray();

        byte[] key = hmac(uint32Bytes(issuedAt), certificate.getBytes(StandardCharsets.UTF_8));
        key = hmac(uint32Bytes(salt), key);

        ByteArrayOutputStream content = new ByteArrayOutputStream();
        string(content, hmac(key, signingInfo));
        content.write(signingInfo);

        Deflater deflater = new Deflater();
        deflater.setInput(content.toByteArray());
        deflater.finish();
        ByteArrayOutputStream packed = new ByteArrayOutputStream();
        byte[] buffer = new byte[256];
        while (!deflater.finished()) {
            packed.write(buffer, 0, deflater.deflate(buffer));
        }
        deflater.end();
        return "007" + Base64.encodeToString(packed.toByteArray(), Base64.NO_WRAP);
    }

    private static byte[] hmac(byte[] key, byte[] message) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(message);
    }

    private static void uint16(ByteArrayOutputStream out, int v) {
        out.write(v);
        out.write(v >>> 8);
    }

    private static void uint32(ByteArrayOutputStream out, int v) {
        uint16(out, v);
        uint16(out, v >>> 16);
    }

    private static byte[] uint32Bytes(int v) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        uint32(out, v);
        return out.toByteArray();
    }

    private static void string(ByteArrayOutputStream out, byte[] v) {
        uint16(out, v.length);
        out.write(v, 0, v.length);
    }
}
