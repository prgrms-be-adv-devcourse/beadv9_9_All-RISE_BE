package com.zari.common.crypto;

import com.zari.common.crypto.CryptoProperties.KeySet;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public class AesGcmCryptoService implements CryptoService {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String DELIMITER = ":";
    private static final int KEY_BYTES = 32;
    private static final int IV_BYTES = 12;
    private static final int TAG_BYTES = 16;

    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<KeyPurpose, PurposeKeys> keysByPurpose = new EnumMap<>(KeyPurpose.class);

    /** 키가 빠졌거나 잘못되면 첫 암호화 때가 아니라 앱이 시작될 때 실패하도록 여기서 모두 검증한다. */
    public AesGcmCryptoService(CryptoProperties properties) {
        for (KeyPurpose purpose : KeyPurpose.values()) {
            KeySet keySet = properties.keys() == null ? null : properties.keys().get(purpose);
            keysByPurpose.put(purpose, loadKeys(purpose, keySet));
        }
        validateDistinctKeys();
    }

    @Override
    public String encrypt(KeyPurpose purpose, String plainText) {
        Objects.requireNonNull(purpose, "purpose");
        Objects.requireNonNull(plainText, "plainText");

        PurposeKeys keys = keysByPurpose.get(purpose);
        // 같은 키로 IV를 다시 쓰면 GCM의 안전성이 깨지므로 매번 새로 만든다
        byte[] iv = new byte[IV_BYTES];
        secureRandom.nextBytes(iv);
        try {
            Cipher cipher = initCipher(Cipher.ENCRYPT_MODE, keys.activeKey(), iv, purpose);
            byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            byte[] payload =
                    ByteBuffer.allocate(iv.length + encrypted.length)
                            .put(iv)
                            .put(encrypted)
                            .array();
            return String.join(
                    DELIMITER,
                    purpose.name(),
                    keys.activeVersion(),
                    Base64.getEncoder().encodeToString(payload));
        } catch (GeneralSecurityException e) {
            throw new CryptoException("암호화에 실패했습니다.", e);
        }
    }

    @Override
    public String decrypt(String cipherText) {
        Objects.requireNonNull(cipherText, "cipherText");

        String[] parts = cipherText.split(DELIMITER, -1);
        if (parts.length != 3) {
            throw new CryptoException("암호문 형식이 올바르지 않습니다.");
        }
        KeyPurpose purpose = parsePurpose(parts[0]);
        SecretKey key = keysByPurpose.get(purpose).versions().get(parts[1]);
        if (key == null) {
            throw new CryptoException("암호문의 키 버전에 해당하는 키가 없습니다.");
        }
        byte[] payload = decodePayload(parts[2]);
        ByteBuffer buffer = ByteBuffer.wrap(payload);
        byte[] iv = new byte[IV_BYTES];
        buffer.get(iv);
        byte[] encrypted = new byte[buffer.remaining()];
        buffer.get(encrypted);
        try {
            Cipher cipher = initCipher(Cipher.DECRYPT_MODE, key, iv, purpose);
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new CryptoException("복호화에 실패했습니다.", e);
        }
    }

    private Cipher initCipher(int mode, SecretKey key, byte[] iv, KeyPurpose purpose)
            throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(mode, key, new GCMParameterSpec(TAG_BYTES * Byte.SIZE, iv));
        // 암호문에 적힌 용도도 함께 인증해서, 용도를 바꿔 적은 암호문은 풀리지 않게 한다
        cipher.updateAAD(purpose.name().getBytes(StandardCharsets.UTF_8));
        return cipher;
    }

    private static KeyPurpose parsePurpose(String value) {
        try {
            return KeyPurpose.valueOf(value);
        } catch (IllegalArgumentException e) {
            // 암호화하지 않은 값이 들어왔을 수 있어 원래 값이 담긴 예외를 cause로 넘기지 않는다
            throw new CryptoException("암호문의 용도를 알 수 없습니다.");
        }
    }

    private static byte[] decodePayload(String value) {
        byte[] payload;
        try {
            payload = Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException e) {
            throw new CryptoException("암호문 형식이 올바르지 않습니다.");
        }
        if (payload.length < IV_BYTES + TAG_BYTES) {
            throw new CryptoException("암호문 형식이 올바르지 않습니다.");
        }
        return payload;
    }

    /** 두 용도가 같은 키를 쓰면 하나만 유출돼도 모두 풀리므로, 이전 버전 키까지 서로 다른지 확인한다. */
    private void validateDistinctKeys() {
        Map<SecretKey, KeyPurpose> owners = new HashMap<>();
        keysByPurpose.forEach((purpose, keys) -> {
            for (SecretKey key : keys.versions().values()) {
                KeyPurpose owner = owners.putIfAbsent(key, purpose);
                if (owner != null && owner != purpose) {
                    throw new IllegalStateException(
                            "용도가 다른 암호화 키는 서로 달라야 합니다: " + owner + ", " + purpose);
                }
            }
        });
    }

    private static PurposeKeys loadKeys(KeyPurpose purpose, KeySet keySet) {
        if (keySet == null || keySet.versions() == null || keySet.versions().isEmpty()) {
            throw new IllegalStateException("암호화 키 설정이 없습니다: " + purpose);
        }
        Map<String, SecretKey> versions = new HashMap<>();
        keySet.versions()
                .forEach((version, encoded) ->
                        versions.put(version, toKey(purpose, version, encoded)));

        String activeVersion = keySet.activeVersion();
        if (activeVersion == null || !versions.containsKey(activeVersion)) {
            throw new IllegalStateException("active-version에 해당하는 암호화 키가 없습니다: " + purpose);
        }
        return new PurposeKeys(activeVersion, versions);
    }

    private static SecretKey toKey(KeyPurpose purpose, String version, String encoded) {
        String name = purpose + " " + version;
        if (version.contains(DELIMITER)) {
            throw new IllegalStateException("암호화 키 버전에는 ':'를 쓸 수 없습니다: " + name);
        }
        byte[] key;
        try {
            key = Base64.getDecoder().decode(encoded == null ? "" : encoded);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("암호화 키가 없거나 Base64 형식이 아닙니다: " + name);
        }
        if (key.length != KEY_BYTES) {
            throw new IllegalStateException("암호화 키는 32바이트여야 합니다: " + name);
        }
        return new SecretKeySpec(key, "AES");
    }

    private record PurposeKeys(String activeVersion, Map<String, SecretKey> versions) {

        SecretKey activeKey() {
            return versions.get(activeVersion);
        }
    }
}
