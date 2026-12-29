package com.zari.order.infrastructure.adapter;

import com.zari.order.application.port.MemberLockPort;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class PostgresMemberLockAdapter implements MemberLockPort {

    private final JdbcTemplate jdbcTemplate;

    // 회원 ID를 기준으로 트랜잭션 단위의 배타적 잠금 획득
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void lock(Long userId) {
        jdbcTemplate.query("SELECT pg_advisory_xact_lock(?)", rs -> {}, userId);
    }
}
