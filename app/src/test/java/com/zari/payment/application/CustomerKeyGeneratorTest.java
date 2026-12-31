package com.zari.payment.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CustomerKeyGeneratorTest {

    private final CustomerKeyGenerator generator = new CustomerKeyGenerator("test-secret");

    @Test
    @DisplayName("같은 회원이면 항상 같은 64자 hex 값이 나온다")
    void sameUser() {
        // when
        String result = generator.generate(1L);

        // then
        assertThat(result).matches("[0-9a-f]{64}").isEqualTo(generator.generate(1L));
    }

    @Test
    @DisplayName("회원이 다르면 값도 다르다")
    void differentUser() {
        assertThat(generator.generate(1L)).isNotEqualTo(generator.generate(2L));
    }

    @Test
    @DisplayName("비밀키가 다르면 같은 회원이어도 값이 다르다")
    void differentSecret() {
        // given
        CustomerKeyGenerator other = new CustomerKeyGenerator("other-secret");

        // when & then
        assertThat(generator.generate(1L)).isNotEqualTo(other.generate(1L));
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {"", " "})
    @DisplayName("비밀키가 비어 있으면 만들 수 없다")
    void blankSecret(String secret) {
        assertThatThrownBy(() -> new CustomerKeyGenerator(secret))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("customerKey 비밀키가 비어 있습니다.");
    }
}
