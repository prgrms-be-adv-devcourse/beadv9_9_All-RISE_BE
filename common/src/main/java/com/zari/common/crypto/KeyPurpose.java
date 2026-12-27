package com.zari.common.crypto;

/** 암호화 키의 용도. 이름이 암호문 앞부분에 저장되므로 이미 쓰고 있는 값의 이름은 바꾸지 않는다. */
public enum KeyPurpose {
    PAYMENT,
    SETTLEMENT
}
