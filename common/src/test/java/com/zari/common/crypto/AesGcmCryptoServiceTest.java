package com.zari.common.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zari.common.crypto.CryptoProperties.KeySet;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class AesGcmCryptoServiceTest {

    private static final String ACCOUNT = "110123456789";
    private static final String KEY_A = key(32, 1);
    private static final String KEY_B = key(32, 2);

    private final CryptoService cryptoService = service(new KeySet("v1", Map.of("v1", KEY_A)));

    @ParameterizedTest
    @ValueSource(strings = {ACCOUNT, "", "한글과 emoji 🎫"})
    @DisplayName("암호화한 값을 복호화하면 원래 값이 나온다")
    void roundTrip(String plainText) {
        // when
        String encrypted = cryptoService.encrypt(KeyPurpose.PAYMENT, plainText);

        // then
        assertThat(encrypted).startsWith("PAYMENT:v1:");
        assertThat(cryptoService.decrypt(encrypted)).isEqualTo(plainText);
    }

    @Test
    @DisplayName("같은 값을 두 번 암호화하면 결과가 다르다")
    void differentCipherTextEachTime() {
        // when
        String first = cryptoService.encrypt(KeyPurpose.PAYMENT, ACCOUNT);
        String second = cryptoService.encrypt(KeyPurpose.PAYMENT, ACCOUNT);

        // then
        assertThat(first).isNotEqualTo(second);
    }

    @Test
    @DisplayName("암호문이 한 글자라도 바뀌면 복호화에 실패한다")
    void tamperedCipherText() {
        // given
        String encrypted = cryptoService.encrypt(KeyPurpose.PAYMENT, ACCOUNT);
        int index = encrypted.lastIndexOf(':') + 20;
        char changed = encrypted.charAt(index) == 'A' ? 'B' : 'A';
        String tampered = encrypted.substring(0, index) + changed + encrypted.substring(index + 1);

        // when & then
        assertThatThrownBy(() -> cryptoService.decrypt(tampered))
                .isInstanceOf(CryptoException.class);
    }

    @Test
    @DisplayName("두 용도의 키가 같아도 다른 용도로 바꾼 암호문은 복호화에 실패한다")
    void differentPurpose() {
        // given: 키가 달라서가 아니라 AAD 때문에 실패하는지 보려고 두 용도에 같은 키를 쓴다
        String encrypted = cryptoService.encrypt(KeyPurpose.PAYMENT, ACCOUNT);
        String moved = encrypted.replaceFirst("PAYMENT", "SETTLEMENT");

        // when & then
        assertThatThrownBy(() -> cryptoService.decrypt(moved)).isInstanceOf(CryptoException.class);
    }

    @Test
    @DisplayName("active 버전을 v2로 바꿔도 v1으로 암호화한 값을 복호화한다")
    void keyRotation() {
        // given
        String encryptedByV1 = cryptoService.encrypt(KeyPurpose.PAYMENT, ACCOUNT);
        CryptoService rotated = service(new KeySet("v2", Map.of("v1", KEY_A, "v2", KEY_B)));

        // when
        String encryptedByV2 = rotated.encrypt(KeyPurpose.PAYMENT, ACCOUNT);

        // then
        assertThat(encryptedByV2).startsWith("PAYMENT:v2:");
        assertThat(rotated.decrypt(encryptedByV2)).isEqualTo(ACCOUNT);
        assertThat(rotated.decrypt(encryptedByV1)).isEqualTo(ACCOUNT);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                ACCOUNT,
                "UNKNOWN:v1:AAAA",
                "PAYMENT:v9:AAAA",
                "PAYMENT:v1:AAAA",
                "PAYMENT:v1:110-123-456789"
            })
    @DisplayName("형식이 잘못된 값은 복호화에 실패하고, 예외에 그 값을 담지 않는다")
    void malformedCipherText(String value) {
        assertThatThrownBy(() -> cryptoService.decrypt(value))
                .isInstanceOf(CryptoException.class)
                .hasNoCause()
                .hasMessageNotContaining(value);
    }

    @Test
    @DisplayName("용도별 키 설정이 하나라도 없으면 생성에 실패한다")
    void missingPurpose() {
        // given
        KeySet keySet = new KeySet("v1", Map.of("v1", KEY_A));
        CryptoProperties onlyPayment = new CryptoProperties(Map.of(KeyPurpose.PAYMENT, keySet));

        // when & then
        assertThatThrownBy(() -> new AesGcmCryptoService(onlyPayment))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SETTLEMENT");
        assertThatThrownBy(() -> new AesGcmCryptoService(new CryptoProperties(null)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("키가 비었거나, Base64가 아니거나, 32바이트가 아니면 생성에 실패한다")
    void invalidKey() {
        for (String invalid : new String[] {"", "${ZARI_CRYPTO}", key(16, 1), key(33, 1)}) {
            assertThatThrownBy(() -> service(new KeySet("v1", Map.of("v1", invalid))))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("PAYMENT v1");
        }
    }

    @Test
    @DisplayName("active 버전에 해당하는 키가 없으면 생성에 실패한다")
    void missingActiveVersion() {
        assertThatThrownBy(() -> service(new KeySet("v2", Map.of("v1", KEY_A))))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("설정으로 키를 넣으면 앱이 시작되고, 환경 변수가 없으면 시작에 실패한다")
    void applicationStartup() {
        ApplicationContextRunner runner =
                new ApplicationContextRunner()
                        .withUserConfiguration(CryptoConfig.class)
                        .withPropertyValues(
                                "zari.crypto.keys.PAYMENT.active-version=v1",
                                "zari.crypto.keys.PAYMENT.versions.v1=" + KEY_A,
                                "zari.crypto.keys.SETTLEMENT.active-version=v1");

        runner.withPropertyValues("zari.crypto.keys.SETTLEMENT.versions.v1=" + KEY_B)
                .run(context -> assertThat(context).hasSingleBean(CryptoService.class));
        runner.withPropertyValues("zari.crypto.keys.SETTLEMENT.versions.v1=${ZARI_NOT_SET}")
                .run(context ->
                        assertThat(context)
                                .getFailure()
                                .rootCause()
                                .isInstanceOf(IllegalStateException.class)
                                .hasMessageContaining("SETTLEMENT v1"));
    }

    @Test
    @DisplayName("설정 객체를 문자열로 바꿔도 키 값이 나오지 않는다")
    void hideKeyInToString() {
        // given
        KeySet keySet = new KeySet("v1", Map.of("v1", KEY_A));

        // when
        String text = new CryptoProperties(Map.of(KeyPurpose.PAYMENT, keySet)).toString();

        // then
        assertThat(text).contains("v1").doesNotContain(KEY_A);
    }

    private static CryptoService service(KeySet keySet) {
        return new AesGcmCryptoService(
                new CryptoProperties(
                        Map.of(KeyPurpose.PAYMENT, keySet, KeyPurpose.SETTLEMENT, keySet)));
    }

    private static String key(int length, int fill) {
        byte[] bytes = new byte[length];
        Arrays.fill(bytes, (byte) fill);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
