package com.zari.performance.infrastructure;

import static com.zari.performance.domain.PerformanceImageType.POSTER;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.zari.common.exception.BusinessException;
import com.zari.performance.application.PerformanceAuthorizationService;
import com.zari.performance.application.PerformanceImageService;
import com.zari.performance.domain.PerformanceImageErrorCode;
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
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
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
                    Duration.ofHours(1));

    @Test
    void uploadsPrivatePosterAndSignsGetForOneHour() {
        try (var signer =
                S3Presigner.builder()
                        .region(Region.AP_NORTHEAST_2)
                        .credentialsProvider(
                                StaticCredentialsProvider.create(
                                        AwsBasicCredentials.create("test", "test")))
                        .build()) {
            var storage = new S3PerformanceImageStorage(client, signer, settings);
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
                    .contains("/" + key + "?", "X-Amz-Expires=3600", "X-Amz-Signature=");
            assertThatIllegalArgumentException()
                    .isThrownBy(
                            () -> storage.imageUrl(POSTER, "prod/performances/posters/7/test.png"));
        }
    }

    private static final String KEY =
            "dev/performances/posters/7/5f579a65-d52f-4288-9455-e05dd0851f6a.jpg";
    private final S3Presigner signer = mock(S3Presigner.class);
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
    void failedUploadDoesNotReturnKey() {
        var storage = new S3PerformanceImageStorage(client, mock(S3Presigner.class), settings);
        when(client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenThrow(S3Exception.builder().statusCode(403).build());
        assertThatThrownBy(() ->
                        storage.upload(
                                POSTER, 7, S3PerformanceImageStorage.Format.JPEG, new byte[] {1}))
                .isInstanceOf(S3Exception.class);
    }
}
