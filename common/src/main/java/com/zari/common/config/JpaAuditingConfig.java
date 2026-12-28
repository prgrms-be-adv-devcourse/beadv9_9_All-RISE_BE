package com.zari.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * 생성·수정 시각 자동 입력을 켠다.
 *
 * <p>앱 전체를 띄우면 자동으로 읽힌다. DB만 띄우는 테스트는 설정 클래스를 읽지 않으므로, 각 모듈의 TestcontainersConfiguration이 함께 불러온다.
 */
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {}
