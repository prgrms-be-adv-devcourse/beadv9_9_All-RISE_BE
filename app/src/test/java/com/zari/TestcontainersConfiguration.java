package com.zari;

import com.zari.common.config.JpaAuditingConfig;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

// @DataJpaTest는 설정 클래스를 읽지 않아서 시각 자동 입력이 꺼진다. DB 테스트마다 붙이는 이 클래스에서 함께 켠다
@TestConfiguration(proxyBeanMethods = false)
@Import(JpaAuditingConfig.class)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));
    }
}
