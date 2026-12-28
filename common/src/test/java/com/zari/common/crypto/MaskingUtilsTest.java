package com.zari.common.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

class MaskingUtilsTest {

    @ParameterizedTest
    @CsvSource({"110123456789, 110******789", "1234567, 123*567", "123456, ******", "1, *"})
    @DisplayName("계좌번호는 앞뒤 3자리만 보이고, 6자리 이하는 전부 가린다")
    void maskAccount(String account, String expected) {
        assertThat(MaskingUtils.maskAccount(account)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"박재영, 박*영", "김철, 김*", "남궁민수, 남**수", "김, *"})
    @DisplayName("이름은 가운데를 가리고, 두 글자는 끝 글자를, 한 글자는 전부 가린다")
    void maskName(String name, String expected) {
        assertThat(MaskingUtils.maskName(name)).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @DisplayName("null과 빈 문자열은 예외 없이 그대로 돌려준다")
    void nullAndEmpty(String value) {
        assertThat(MaskingUtils.maskAccount(value)).isEqualTo(value);
        assertThat(MaskingUtils.maskName(value)).isEqualTo(value);
    }
}
