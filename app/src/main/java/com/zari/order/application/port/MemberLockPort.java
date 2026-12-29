package com.zari.order.application.port;

public interface MemberLockPort {

    // 동일 회원의 동시 요청을 직렬화하기 위한 잠금 획득
    void lock(Long userId);
}
