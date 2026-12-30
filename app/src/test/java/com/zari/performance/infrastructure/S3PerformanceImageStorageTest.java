package com.zari.performance.infrastructure;

import static com.zari.performance.domain.PerformanceImageType.POSTER;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.github.benmanes.caffeine.cache.Ticker;
import com.zari.common.exception.BusinessException;
import com.zari.performance.application.PerformanceAuthorizationService;
import com.zari.performance.application.PerformanceImageService;
import com.zari.performance.domain.PerformanceImageErrorCode;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

class S3PerformanceImageStorageTest {
    private final S3Client client = mock(S3Client.class);
    private final PerformanceImageS3Config.Settings settings =
            new PerformanceImageS3Config.Settings(
                    "test-posters",
                    "ap-northeast-2",
                    Map.of(POSTER, "dev/performances/posters"),
                    Duration.ofHours(2));

    @Test
    void uploadsPrivatePosterAndSignsGetForTwoHours() {
        var credentials =
                StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test"));
        try (var signer =
                S3Presigner.builder()
                        .region(Region.AP_NORTHEAST_2)
                        .credentialsProvider(credentials)
                        .build()) {
            var urls = new S3ImageUrls(signer, credentials, settings, Ticker.systemTicker());
            var storage = new S3PerformanceImageStorage(client, urls, settings);
            String key =
                    storage.upload(
                            POSTER, 7, S3PerformanceImageStorage.Format.PNG, new byte[] {1, 2});
            var request = ArgumentCaptor.forClass(PutObjectRequest.class);
            verify(client).putObject(request.capture(), any(RequestBody.class));
            assertThat(request.getValue().bucket()).isEqualTo("test-posters");
            assertThat(request.getValue().key()).isEqualTo(key);
            assertThat(request.getValue().contentType()).isEqualTo("image/png");
            assertThat(request.getValue().acl()).isNull();
            assertThat(request.getValue().metadata()).containsEntry("seller-id", "7");
            assertThat(key).startsWith("dev/performances/posters/7/").endsWith(".png");
            assertThat(storage.imageUrl(POSTER, key))
                    .contains("/" + key + "?", "X-Amz-Expires=7200", "X-Amz-Signature=");
            assertThatIllegalArgumentException()
                    .isThrownBy(
                            () -> storage.imageUrl(POSTER, "prod/performances/posters/7/test.png"));
        }
    }

    private static final String KEY =
            "dev/performances/posters/7/5f579a65-d52f-4288-9455-e05dd0851f6a.jpg";
    private final S3ImageUrls signer = mock(S3ImageUrls.class);
    private final S3PerformanceImageStorage storage =
            new S3PerformanceImageStorage(client, signer, settings);
    private final PerformanceImageService images =
            new PerformanceImageService(storage, mock(PerformanceAuthorizationService.class));

    @Test
    void rejectsInvalidPathsBeforeAnyAwsCall() {
        for (String key :
                new String[] {
                    null,
                    "",
                    KEY.replace("dev/", "prod/"),
                    KEY + "?versionId=1",
                    KEY.replace("/7/", "/7/../8/"),
                    KEY.replace(".jpg", ".svg"),
                    KEY.replace("/7/", "/07/"),
                    KEY.replace("/7/", "/%37/"),
                    KEY.replace("/7/", "/7//"),
                    "https://example.org/" + KEY
                }) {
            assertThatThrownBy(() -> images.verifyOwnership(POSTER, 7, key))
                    .isInstanceOf(BusinessException.class);
            assertThatIllegalArgumentException().isThrownBy(() -> images.imageUrl(POSTER, key));
        }
        assertThatThrownBy(() -> images.verifyOwnership(POSTER, 70, KEY))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(client, signer);
    }

    @Test
    void rejectsOtherImageDirectoriesEvenForTheSameOwner() {
        String otherKey = KEY.replace("/posters/", "/venues/");
        assertThat(storage.isOwnedImage(POSTER, 7, otherKey)).isFalse();
        assertThatIllegalArgumentException().isThrownBy(() -> storage.imageUrl(POSTER, otherKey));
        verifyNoInteractions(client, signer);
    }

    @Test
    void checksActualObjectAndOwner() {
        var valid =
                HeadObjectResponse.builder()
                        .metadata(Map.of("seller-id", "7"))
                        .contentLength(123L)
                        .contentType("image/jpeg")
                        .build();
        when(client.headObject(any(HeadObjectRequest.class)))
                .thenReturn(
                        valid,
                        valid.toBuilder().metadata(Map.of("seller-id", "8")).build(),
                        valid.toBuilder().metadata(Map.of()).build(),
                        valid.toBuilder().contentLength(0L).build(),
                        valid.toBuilder().contentType("image/png").build());
        images.verifyOwnership(POSTER, 7, KEY);
        var request = ArgumentCaptor.forClass(HeadObjectRequest.class);
        verify(client).headObject(request.capture());
        assertThat(request.getValue().bucket()).isEqualTo("test-posters");
        assertThat(request.getValue().key()).isEqualTo(KEY);
        for (int i = 0; i < 4; i++) assertThat(storage.isOwnedImage(POSTER, 7, KEY)).isFalse();
    }

    @ExtendWith(OutputCaptureExtension.class)
    @ParameterizedTest
    @ValueSource(ints = {403, 404, 503})
    void cannotRegisterUnverifiedObjects(int status, CapturedOutput output) {
        when(client.headObject(any(HeadObjectRequest.class)))
                .thenThrow(
                        S3Exception.builder()
                                .statusCode(status)
                                .requestId("trace-47")
                                .message(KEY + "?X-Amz-Signature=private-value")
                                .build());
        assertThatThrownBy(() -> images.verifyOwnership(POSTER, 7, KEY))
                .isInstanceOfSatisfying(
                        BusinessException.class,
                        e ->
                                assertThat(e.getErrorCode())
                                        .isEqualTo(
                                                status == 503
                                                        ? PerformanceImageErrorCode
                                                                .VERIFICATION_FAILED
                                                        : PerformanceImageErrorCode
                                                                .INVALID_IMAGE_KEY));
        assertThat(output.getAll())
                .contains("operation=HeadObject status=" + status, "requestId=trace-47")
                .doesNotContain(KEY, "X-Amz-Signature", "private-value");
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void identifiesCredentialsWithoutLoggingProviderDetails(CapturedOutput output) {
        var config = new PerformanceImageS3Config();
        var credentials = mock(DefaultCredentialsProvider.class);
        when(credentials.resolveCredentials())
                .thenThrow(
                        SdkClientException.create(
                                KEY + "?X-Amz-Signature=private-value",
                                new ConnectException("private-value")));
        try (var s3 = config.performanceImageClient(settings, credentials);
                var presigner = config.performanceImagePresigner(settings)) {
            var urls = config.performanceImageUrls(credentials, presigner, settings);
            var service =
                    new PerformanceImageService(
                            new S3PerformanceImageStorage(s3, urls, settings),
                            mock(PerformanceAuthorizationService.class));
            assertThatThrownBy(() -> service.imageUrl(POSTER, KEY))
                    .isInstanceOf(BusinessException.class);
            assertThatThrownBy(() -> service.verifyOwnership(POSTER, 7, KEY))
                    .isInstanceOf(BusinessException.class);
        }
        assertThat(output.getAll())
                .contains(
                        "operation=PresignGetObject reason=CREDENTIALS",
                        "operation=HeadObject reason=CREDENTIALS")
                .doesNotContain(KEY, "X-Amz-Signature", "private-value");
    }

    @ExtendWith(OutputCaptureExtension.class)
    @ParameterizedTest
    @ValueSource(strings = {"NETWORK", "TIMEOUT", "DNS", "TLS", "UNKNOWN"})
    void distinguishesClientFailuresWithoutLoggingMessages(String reason, CapturedOutput output) {
        var cause =
                switch (reason) {
                    case "NETWORK" -> new ConnectException("private-value");
                    case "TIMEOUT" -> new SocketTimeoutException("private-value");
                    case "DNS" -> new UnknownHostException("private-value");
                    case "TLS" -> new javax.net.ssl.SSLException("private-value");
                    default -> new IllegalStateException("private-value");
                };
        when(client.headObject(any(HeadObjectRequest.class)))
                .thenThrow(
                        SdkClientException.create(
                                KEY + "?X-Amz-Signature=private-value",
                                new RuntimeException(cause)));

        assertThatThrownBy(() -> images.verifyOwnership(POSTER, 7, KEY))
                .isInstanceOf(BusinessException.class);
        assertThat(output.getAll())
                .contains("operation=HeadObject reason=" + reason)
                .doesNotContain(KEY, "X-Amz-Signature", "private-value");
    }

    @Test
    void failedUploadDoesNotReturnKey() {
        var storage = new S3PerformanceImageStorage(client, mock(S3ImageUrls.class), settings);
        when(client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenThrow(S3Exception.builder().statusCode(403).build());
        assertThatThrownBy(() ->
                        storage.upload(
                                POSTER, 7, S3PerformanceImageStorage.Format.JPEG, new byte[] {1}))
                .isInstanceOf(S3Exception.class);
    }
}
