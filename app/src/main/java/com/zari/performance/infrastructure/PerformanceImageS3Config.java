package com.zari.performance.infrastructure;

import com.github.benmanes.caffeine.cache.Ticker;
import com.zari.performance.domain.PerformanceImageType;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.CredentialUtils;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.identity.spi.AwsCredentialsIdentity;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PerformanceImageS3Config.Settings.class)
class PerformanceImageS3Config {
    @ConfigurationProperties("performance.images")
    record Settings(
            String bucket,
            String region,
            Map<PerformanceImageType, String> prefixes,
            Duration urlTtl) {
        String basePath(PerformanceImageType type) {
            String prefix = prefixes.get(type);
            if (prefix == null || prefix.isBlank()) {
                throw new IllegalStateException("이미지 저장 경로가 설정되지 않았습니다: " + type);
            }
            return prefix + "/";
        }
    }

    // SDK가 요청 시점에 로컬 프로필이나 배포 환경의 IAM 역할을 확인한다.
    @Bean
    DefaultCredentialsProvider performanceImageCredentials() {
        return DefaultCredentialsProvider.builder().build();
    }

    @Bean
    S3Client performanceImageClient(Settings settings, DefaultCredentialsProvider credentials) {
        return S3Client.builder()
                .region(Region.of(settings.region()))
                .credentialsProvider(new ImageCredentials(credentials))
                .build();
    }

    // 업로드, 소유권 확인, URL 서명 모두 동일한 공급자를 사용한다.
    private record ImageCredentials(DefaultCredentialsProvider credentials)
            implements AwsCredentialsProvider {
        @Override
        public AwsCredentials resolveCredentials() {
            try {
                return credentials.resolveCredentials();
            } catch (SdkException e) {
                throw SdkClientException.create(
                        "AWS 자격 증명 조회 실패", new S3ImageFailure.CredentialResolutionFailure(e));
            }
        }

        @Override
        public CompletableFuture<Void> invalidate(AwsCredentialsIdentity identity) {
            return credentials.invalidate(identity);
        }
    }

    @Bean
    S3Presigner performanceImagePresigner(Settings settings) {
        return S3Presigner.builder().region(Region.of(settings.region())).build();
    }

    @Bean
    S3ImageUrls performanceImageUrls(S3Client client, S3Presigner signer, Settings settings) {
        return new S3ImageUrls(
                signer,
                CredentialUtils.toCredentialsProvider(
                        client.serviceClientConfiguration().credentialsProvider()),
                settings,
                Ticker.systemTicker());
    }
}
