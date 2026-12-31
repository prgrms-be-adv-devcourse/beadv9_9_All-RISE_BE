package com.zari.performance.infrastructure;

import static com.zari.performance.domain.PerformanceImageType.POSTER;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mockStatic;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentials;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

class S3ImageUrlsTest {
    private final AtomicLong nanos = new AtomicLong();
    private final AtomicInteger calls = new AtomicInteger();
    private AwsCredentials current = AwsBasicCredentials.create("poster", "test");
    private final S3Presigner signer =
            S3Presigner.builder()
                    .region(Region.AP_NORTHEAST_2)
                    .credentialsProvider(
                            StaticCredentialsProvider.create(
                                    AwsBasicCredentials.create("fallback", "test")))
                    .build();

    @AfterEach
    void close() {
        signer.close();
    }

    private S3ImageUrls urls(long minutes) {
        var settings =
                new PerformanceImageS3Config.Settings(
                        "test-posters",
                        "ap-northeast-2",
                        Map.of(POSTER, "test/posters"),
                        Duration.ofMinutes(minutes));
        return new S3ImageUrls(
                signer,
                () -> {
                    calls.incrementAndGet();
                    if (current == null) throw SdkClientException.create("credentials unavailable");
                    return current;
                },
                settings,
                nanos::get);
    }

    @Test
    void reusesByObjectKeyAndRefreshesWithoutExtendingOnRead() {
        var urls = urls(120);
        String first = urls.get(POSTER, "a.jpg");
        assertThat(first).contains("X-Amz-Credential=poster");
        assertThat(urls.get(POSTER, "b.jpg")).isNotEqualTo(first);
        nanos.set(Duration.ofMinutes(59).toNanos());
        assertThat(urls.get(POSTER, "a.jpg")).isEqualTo(first);
        assertThat(calls.get()).isEqualTo(2);
        nanos.set(Duration.ofMinutes(60).toNanos());
        current = AwsBasicCredentials.create("new-key", "test");
        assertThat(urls.get(POSTER, "a.jpg")).contains("X-Amz-Credential=new-key");
        assertThat(calls.get()).isEqualTo(3);
    }

    @Test
    void signsPrivateBrowserCachePolicyForPosters() {
        var url = URI.create(urls(120).get(POSTER, "a.jpg"));
        assertThat(url.getQuery().split("&"))
                .contains(
                        "response-cache-control=private, max-age=3600, must-revalidate",
                        "X-Amz-Expires=7200");
    }

    @Test
    void capsReuseAtOneHourEvenForLongerSignatures() {
        var urls = urls(180);
        urls.get(POSTER, "a.jpg");
        nanos.set(Duration.ofHours(1).toNanos());
        urls.get(POSTER, "a.jpg");
        assertThat(calls.get()).isEqualTo(2);
    }

    @Test
    void shortUrlLifetimeLimitsCaching() {
        var urls = urls(65);
        urls.get(POSTER, "a.jpg");
        nanos.set(Duration.ofMinutes(5).toNanos());
        urls.get(POSTER, "a.jpg");
        assertThat(calls.get()).isEqualTo(2);
    }

    @Test
    void switchesToRenewedRoleCredentialsAnHourBeforeSessionExpiry() {
        current = session("old-role", Instant.now().plus(Duration.ofMinutes(90)));
        var urls = urls(120);
        String first = urls.get(POSTER, "a.jpg");
        assertThat(first).contains("X-Amz-Credential=old-role");
        current = session("new-role", Instant.now().plus(Duration.ofHours(6)));
        nanos.set(Duration.ofMinutes(29).toNanos());
        assertThat(urls.get(POSTER, "a.jpg")).isEqualTo(first);
        nanos.set(Duration.ofMinutes(30).toNanos());
        assertThat(urls.get(POSTER, "a.jpg")).contains("X-Amz-Credential=new-role");
        assertThat(calls.get()).isEqualTo(2);
    }

    @Test
    void rejectsExpiredSessionAndRecoversOnNextRequest() {
        current = session("expired", Instant.now().minusSeconds(1));
        var urls = urls(120);
        assertThatThrownBy(() -> urls.get(POSTER, "a.jpg")).isInstanceOf(SdkClientException.class);
        current = session("renewed", Instant.now().plus(Duration.ofHours(6)));
        assertThat(urls.get(POSTER, "a.jpg")).contains("X-Amz-Credential=renewed");
        assertThat(calls.get()).isEqualTo(2);
    }

    private AwsSessionCredentials session(String id, Instant expiry) {
        return AwsSessionCredentials.builder()
                .accessKeyId(id)
                .secretAccessKey("test")
                .sessionToken("token")
                .expirationTime(expiry)
                .build();
    }

    @ParameterizedTest
    @CsvSource({"3599, 2", "3600, 2", "3601, 1"})
    void cachesOnlyWhenSessionHasMoreThanOneHourLeft(long secondsLeft, int expectedCalls) {
        Instant now = Instant.now();
        current = session("temp", now.plusSeconds(secondsLeft));
        var urls = urls(120);

        // 서명하는 동안에도 남은 시간이 정확히 경계값에 머물도록 고정한다.
        try (var time = mockStatic(Instant.class, CALLS_REAL_METHODS)) {
            time.when(Instant::now).thenReturn(now);
            urls.get(POSTER, "a.jpg");
            urls.get(POSTER, "a.jpg");
            assertThat(calls.get()).isEqualTo(expectedCalls);
        }
    }

    @Test
    void doesNotCacheSessionWithUnknownExpiry() {
        current = AwsSessionCredentials.create("temp", "test", "token");
        var urls = urls(120);
        urls.get(POSTER, "a.jpg");
        urls.get(POSTER, "a.jpg");
        assertThat(calls.get()).isEqualTo(2);
    }

    @Test
    void retriesAfterFailure() {
        var urls = urls(120);
        current = null;
        assertThatThrownBy(() -> urls.get(POSTER, "a.jpg")).isInstanceOf(SdkClientException.class);
        current = AwsBasicCredentials.create("recovered", "test");
        assertThat(urls.get(POSTER, "a.jpg")).contains("X-Amz-Credential=recovered");
    }

    @Test
    void signsOnceForConcurrentRequests() throws Exception {
        var urls = urls(120);
        var start = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var results = new ArrayList<Future<String>>();
            for (int i = 0; i < 20; i++) {
                results.add(
                        executor.submit(() -> {
                            start.await();
                            return urls.get(POSTER, "a.jpg");
                        }));
            }
            start.countDown();
            for (var result : results) assertThat(result.get()).isEqualTo(results.getFirst().get());
        }
        assertThat(calls.get()).isOne();
    }
}
