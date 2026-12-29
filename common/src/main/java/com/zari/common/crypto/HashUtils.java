package com.zari.common.crypto;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Objects;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 같은 값인지 비교할 때 쓰는 단방향 해시. 결과는 64자 소문자 hex다.
 *
 * <p>계산이 빨라 대입 공격에 약하므로 비밀번호에는 쓰지 않는다. 비밀번호는 bcrypt를 쓴다.
 */
public final class HashUtils {

    private static final String SHA_256 = "SHA-256";
    private static final String HMAC_SHA_256 = "HmacSHA256";

    private HashUtils() {}

    /** 리프레시 토큰처럼 충분히 긴 랜덤 값에 쓴다. */
    public static String sha256(String value) {
        Objects.requireNonNull(value, "value");
        try {
            MessageDigest digest = MessageDigest.getInstance(SHA_256);
            return toHex(digest.digest(toBytes(value)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("SHA-256 해시에 실패했습니다.", e);
        }
    }

    /**
     * 회원 ID처럼 추측하기 쉬운 값에 쓴다. 키를 모르면 같은 해시를 만들 수 없다.
     *
     * <p>용도: 토스 결제창에 회원 ID 대신 넘길 customerKey를 만든다.
     */
    public static String hmacSha256(String key, String value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        if (key.isBlank()) {
            throw new IllegalArgumentException("HMAC 키가 비어 있습니다.");
        }
        try {
            Mac mac = Mac.getInstance(HMAC_SHA_256);
            mac.init(new SecretKeySpec(toBytes(key), HMAC_SHA_256));
            return toHex(mac.doFinal(toBytes(value)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 해시에 실패했습니다.", e);
        }
    }

    private static byte[] toBytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static String toHex(byte[] bytes) {
        return HexFormat.of().formatHex(bytes);
    }
}
