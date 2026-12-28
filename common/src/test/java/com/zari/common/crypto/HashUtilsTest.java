package com.zari.common.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class HashUtilsTest {

    @Test
    @DisplayName("SHA-256 표준 예시와 같은 결과가 나온다")
    void sha256() {
        assertThat(HashUtils.sha256("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    @DisplayName("같은 값은 항상 같은 64자, 다른 값은 다른 결과가 나온다")
    void sha256IsDeterministic() {
        // when
        String hash = HashUtils.sha256("refresh-token-value");

        // then
        assertThat(hash).hasSize(64).isEqualTo(HashUtils.sha256("refresh-token-value"));
        assertThat(hash).isNotEqualTo(HashUtils.sha256("refresh-token-valuf"));
    }

    @Test
    @DisplayName("HMAC-SHA256 표준 예시(RFC 4231)와 같은 결과가 나온다")
    void hmacSha256() {
        assertThat(HashUtils.hmacSha256("Jefe", "what do ya want for nothing?"))
                .isEqualTo("5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843");
    }

    @Test
    @DisplayName("값이 같아도 키가 다르면 HMAC 결과가 다르다")
    void hmacSha256WithDifferentKey() {
        assertThat(HashUtils.hmacSha256("key-a", "1"))
                .isNotEqualTo(HashUtils.hmacSha256("key-b", "1"));
    }

    @Test
    @DisplayName("해시할 값이나 키가 없으면 예외가 난다")
    void missingValue() {
        assertThatThrownBy(() -> HashUtils.sha256(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> HashUtils.hmacSha256("key", null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> HashUtils.hmacSha256(null, "value"))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> HashUtils.hmacSha256(" ", "value"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
