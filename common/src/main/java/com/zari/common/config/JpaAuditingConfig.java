package com.zari.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * 생성·수정 시각 자동 입력을 켠다.
 *
 * <p>앱 전체를 띄우면 자동으로 읽힌다. {@code @DataJpaTest}는 설정 클래스를 읽지 않으므로 테스트에서 직접 {@code @Import}해야 한다.
 */
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {}
