package com.zari.performance.infrastructure;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PosterS3Config.Settings.class)
class PosterS3Config {
    @ConfigurationProperties("performance.poster")
    record Settings(String bucket, String region, String prefix, Duration urlTtl) {}

    // SDK가 요청 시점에 로컬 프로필이나 배포 환경의 IAM 역할을 확인한다.
    @Bean
    S3Client posterS3Client(Settings settings) {
        return S3Client.builder().region(Region.of(settings.region())).build();
    }

    @Bean
    S3Presigner posterPresigner(Settings settings) {
        return S3Presigner.builder().region(Region.of(settings.region())).build();
    }
}
