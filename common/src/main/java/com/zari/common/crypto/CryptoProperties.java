package com.zari.common.crypto;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("zari.crypto")
public record CryptoProperties(Map<KeyPurpose, KeySet> keys) {

    public record KeySet(String activeVersion, Map<String, String> versions) {

        // record 기본 toString은 키 값을 그대로 출력하므로 로그에 남지 않게 버전만 보여준다
        @Override
        public String toString() {
            return "KeySet[activeVersion="
                    + activeVersion
                    + ", versions="
                    + (versions == null ? null : versions.keySet())
                    + "]";
        }
    }
}
