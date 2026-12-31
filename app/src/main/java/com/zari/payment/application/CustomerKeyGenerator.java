package com.zari.payment.application;

import com.zari.common.crypto.HashUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 토스 결제창에 넘길 customerKey 생성. 회원 ID는 짐작하기 쉬워서 그대로 넘기지 않고 HMAC으로 바꾼다. */
@Component
public class CustomerKeyGenerator {

    private final String secret;

    public CustomerKeyGenerator(@Value("${zari.toss.customer-key-secret}") String secret) {
        if (secret.isBlank()) {
            throw new IllegalStateException("customerKey 비밀키가 비어 있습니다.");
        }
        this.secret = secret;
    }

    /** 같은 회원이면 항상 같은 값이 나온다. */
    public String generate(Long userId) {
        return HashUtils.hmacSha256(secret, String.valueOf(userId));
    }
}
