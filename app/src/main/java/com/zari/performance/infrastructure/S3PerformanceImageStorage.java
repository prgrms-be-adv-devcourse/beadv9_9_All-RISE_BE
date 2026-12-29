package com.zari.performance.infrastructure;

import com.zari.performance.domain.PerformanceImageType;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Slf4j
@Component
@RequiredArgsConstructor
public class S3PerformanceImageStorage {
    private final S3Client client;
    private final S3Presigner presigner;
    private final PerformanceImageS3Config.Settings settings;

    private static final Pattern IMAGE_PATH =
            Pattern.compile(
                    "([1-9][0-9]{0,18})/[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}\\.(jpg|png)");

    public enum Format {
        JPEG("jpg", "image/jpeg"),
        PNG("png", "image/png");

        private final String extension;
        private final String contentType;

        Format(String extension, String contentType) {
            this.extension = extension;
            this.contentType = contentType;
        }
    }

    public String upload(PerformanceImageType type, long ownerId, Format format, byte[] image) {
        if (ownerId <= 0 || image.length == 0) {
            throw new IllegalArgumentException("소유자 ID와 이미지가 필요합니다.");
        }
        String key =
                settings.basePath(type)
                        + ownerId
                        + "/"
                        + UUID.randomUUID()
                        + "."
                        + format.extension;
        var request =
                PutObjectRequest.builder()
                        .bucket(settings.bucket())
                        .key(key)
                        .contentType(format.contentType)
                        .metadata(Map.of(type.ownerMetadataKey(), Long.toString(ownerId)))
                        .build();
        client.putObject(request, RequestBody.fromBytes(image));
        return key;
    }

    private String ownerOf(PerformanceImageType type, String key) {
        String base = settings.basePath(type);
        if (key == null || !key.startsWith(base)) return null;
        var match = IMAGE_PATH.matcher(key.substring(base.length()));
        return match.matches() ? match.group(1) : null;
    }

    public boolean isOwnedImage(PerformanceImageType type, long ownerId, String key) {
        String owner = Long.toString(ownerId);
        if (!owner.equals(ownerOf(type, key))) return false;
        try {
            var object =
                    client.headObject(
                            HeadObjectRequest.builder().bucket(settings.bucket()).key(key).build());
            String contentType =
                    key.endsWith(".png") ? Format.PNG.contentType : Format.JPEG.contentType;
            return owner.equals(object.metadata().get(type.ownerMetadataKey()))
                    && contentType.equals(object.contentType())
                    && object.contentLength() != null
                    && object.contentLength() > 0;
        } catch (S3Exception e) {
            // ListBucket 권한이 없으면 없는 객체도 403이므로 접근 가능 여부를 외부에 노출하지 않는다.
            if (e.statusCode() == 403 || e.statusCode() == 404) {
                log.warn(
                        "이미지 확인 실패 operation=HeadObject status={} requestId={}",
                        e.statusCode(),
                        e.requestId());
                return false;
            }
            throw e;
        }
    }

    // 공연 조회 시 DB에 저장된 키만 전달한다. 외부 요청에서 임의의 키를 받지 않는다.
    public String imageUrl(PerformanceImageType type, String key) {
        if (ownerOf(type, key) == null) {
            throw new IllegalArgumentException("이미지 저장 경로가 올바르지 않습니다.");
        }
        var request = GetObjectRequest.builder().bucket(settings.bucket()).key(key).build();
        return presigner
                .presignGetObject(
                        p -> p.signatureDuration(settings.urlTtl()).getObjectRequest(request))
                .url()
                .toExternalForm();
    }
}
