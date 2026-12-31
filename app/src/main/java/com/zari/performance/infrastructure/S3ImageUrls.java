package com.zari.performance.infrastructure;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;
import com.github.benmanes.caffeine.cache.Ticker;
import com.zari.performance.domain.PerformanceImageType;
import java.time.Duration;
import java.time.Instant;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

final class S3ImageUrls {
    // 공개 포스터에만 적용한다. 브라우저 캐시 시간은 이미지 응답 시점부터 계산된다.
    private static final String POSTER_CACHE_CONTROL = "private, max-age=3600, must-revalidate";
    private static final Duration MAX_CACHE_TIME = Duration.ofHours(1);
    // 목록에서 늦게 로딩되는 포스터를 위해 실제 만료 한 시간 전부터 URL 재사용을 중단한다.
    private static final Duration REFRESH_MARGIN = Duration.ofHours(1);

    private final S3Presigner signer;
    private final AwsCredentialsProvider credentials;
    private final PerformanceImageS3Config.Settings settings;
    private final Cache<String, SignedUrl> posters;

    private record SignedUrl(String url, Duration cacheTime) {}

    S3ImageUrls(
            S3Presigner signer,
            AwsCredentialsProvider credentials,
            PerformanceImageS3Config.Settings settings,
            Ticker ticker) {
        this.signer = signer;
        this.credentials = credentials;
        this.settings = settings;
        // 공연 포스터에만 적용한다. 조회해도 만료 시점은 연장되지 않는다.
        posters =
                Caffeine.newBuilder()
                        .maximumSize(1_000)
                        .ticker(ticker)
                        .expireAfter(
                                Expiry.creating((String key, SignedUrl value) -> value.cacheTime()))
                        .build();
    }

    String get(PerformanceImageType type, String key) {
        if (type != PerformanceImageType.POSTER) return sign(type, key).url();
        return posters.get(key, k -> sign(type, k)).url();
    }

    private SignedUrl sign(PerformanceImageType type, String key) {
        // 만료 시간을 검사한 자격 증명과 실제 서명에 쓰는 자격 증명을 일치시킨다.
        var current = credentials.resolveCredentials();
        var request =
                GetObjectRequest.builder()
                        .bucket(settings.bucket())
                        .key(key)
                        .overrideConfiguration(c ->
                                c.credentialsProvider(StaticCredentialsProvider.create(current)));
        if (type == PerformanceImageType.POSTER) {
            request.responseCacheControl(POSTER_CACHE_CONTROL);
        }
        var signed =
                signer.presignGetObject(p ->
                        p.signatureDuration(settings.urlTtl()).getObjectRequest(request.build()));
        Instant expires = signed.expiration();
        if (current.expirationTime().isPresent()) {
            Instant sessionEnd = current.expirationTime().get();
            if (sessionEnd.isBefore(expires)) expires = sessionEnd;
        } else if (current instanceof AwsSessionCredentials) {
            // 만료 시각을 모르는 임시 자격 증명은 재사용하지 않는다.
            return new SignedUrl(signed.url().toExternalForm(), Duration.ZERO);
        }
        Duration remaining = Duration.between(Instant.now(), expires);
        if (remaining.isNegative() || remaining.isZero()) {
            throw SdkClientException.create("이미지 서명 또는 AWS 자격 증명이 만료되었습니다.");
        }
        Duration ttl = remaining.minus(REFRESH_MARGIN);
        if (ttl.isNegative()) ttl = Duration.ZERO;
        if (ttl.compareTo(MAX_CACHE_TIME) > 0) ttl = MAX_CACHE_TIME;
        return new SignedUrl(signed.url().toExternalForm(), ttl);
    }
}
