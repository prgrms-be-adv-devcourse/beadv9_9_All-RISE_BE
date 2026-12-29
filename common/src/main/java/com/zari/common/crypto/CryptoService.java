package com.zari.common.crypto;

public interface CryptoService {

    /** 평문을 {@code 용도:버전:Base64} 형식의 저장용 암호문으로 바꾼다. 같은 평문도 매번 결과가 다르다. */
    String encrypt(KeyPurpose purpose, String plainText);

    /**
     * 저장된 암호문을 평문으로 되돌린다.
     *
     * @throws CryptoException 형식이 잘못됐거나, 키가 없거나, 암호문이 변조된 경우
     */
    String decrypt(String cipherText);
}
