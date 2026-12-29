package com.zari.common.crypto;

/**
 * 암호화·복호화 실패. 사용자가 고칠 수 없는 서버 문제라 BusinessException을 상속하지 않는다. 그래야 전역 예외 처리에서 error 로그가 남고 500으로
 * 응답한다.
 */
public class CryptoException extends RuntimeException {

    public CryptoException(String message) {
        super(message);
    }

    public CryptoException(String message, Throwable cause) {
        super(message, cause);
    }
}
