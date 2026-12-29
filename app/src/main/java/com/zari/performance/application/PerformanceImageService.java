package com.zari.performance.application;

import com.zari.common.auth.AuthUser;
import com.zari.common.exception.BusinessException;
import com.zari.performance.domain.PerformanceImageErrorCode;
import com.zari.performance.domain.PerformanceImageType;
import com.zari.performance.infrastructure.S3PerformanceImageStorage;
import com.zari.performance.infrastructure.S3PerformanceImageStorage.Format;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.exception.SdkServiceException;

@Slf4j
@Service
@RequiredArgsConstructor
public class PerformanceImageService {
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    // 압축된 파일 크기가 작아도 디코딩할 때 메모리를 과도하게 쓸 수 있다.
    private static final long MAX_PIXELS = 25_000_000L;
    private final S3PerformanceImageStorage storage;
    private final PerformanceAuthorizationService authorization;

    public String uploadPoster(AuthUser user, MultipartFile file) {
        long sellerId = authorization.requireActiveSellerId(user);
        return upload(PerformanceImageType.POSTER, sellerId, file);
    }

    private String upload(PerformanceImageType type, long ownerId, MultipartFile file) {
        if (file == null || file.isEmpty())
            throw new BusinessException(PerformanceImageErrorCode.INVALID_FILE);
        if (file.getSize() > MAX_BYTES)
            throw new BusinessException(PerformanceImageErrorCode.FILE_TOO_LARGE);
        Format format = formatOf(file.getOriginalFilename());
        byte[] bytes;
        try {
            bytes = file.getBytes();
            validateImage(bytes, format);
        } catch (IOException | IllegalArgumentException e) {
            throw new BusinessException(PerformanceImageErrorCode.INVALID_FORMAT);
        }
        try {
            return storage.upload(type, ownerId, format, bytes);
        } catch (SdkException e) {
            logFailure("PutObject", e);
            throw new BusinessException(PerformanceImageErrorCode.UPLOAD_FAILED);
        }
    }

    public void verifyOwnership(PerformanceImageType type, long ownerId, String key) {
        try {
            if (!storage.isOwnedImage(type, ownerId, key)) {
                throw new BusinessException(PerformanceImageErrorCode.INVALID_IMAGE_KEY);
            }
        } catch (SdkException e) {
            logFailure("HeadObject", e);
            throw new BusinessException(PerformanceImageErrorCode.VERIFICATION_FAILED);
        }
    }

    public String imageUrl(PerformanceImageType type, String storedKey) {
        try {
            return storage.imageUrl(type, storedKey);
        } catch (SdkException e) {
            logFailure("PresignGetObject", e);
            throw new BusinessException(PerformanceImageErrorCode.VERIFICATION_FAILED);
        }
    }

    // SDK 예외 메시지에는 요청 경로나 서명 정보가 포함될 수 있다.
    private void logFailure(String operation, SdkException e) {
        if (e instanceof SdkServiceException service) {
            log.error(
                    "이미지 S3 처리 실패 operation={} status={} requestId={}",
                    operation,
                    service.statusCode(),
                    service.requestId());
        } else {
            log.error("이미지 S3 처리 실패 operation={} type={}", operation, e.getClass().getSimpleName());
        }
    }

    private Format formatOf(String name) {
        if (name == null || !name.contains("."))
            throw new BusinessException(PerformanceImageErrorCode.INVALID_FORMAT);
        return switch (name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT)) {
            case "jpg", "jpeg" -> Format.JPEG;
            case "png" -> Format.PNG;
            default -> throw new BusinessException(PerformanceImageErrorCode.INVALID_FORMAT);
        };
    }

    private void validateImage(byte[] bytes, Format format) throws IOException {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext())
                throw new BusinessException(PerformanceImageErrorCode.INVALID_FORMAT);
            var reader = readers.next();
            try {
                if (!format.name().equalsIgnoreCase(reader.getFormatName())) {
                    throw new BusinessException(PerformanceImageErrorCode.INVALID_FORMAT);
                }
                reader.setInput(input, true, true);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw new BusinessException(PerformanceImageErrorCode.TOO_MANY_PIXELS);
                }
                // 일부 이미지 디코더는 잘린 파일도 경고만 남기고 복원한다.
                reader.addIIOReadWarningListener((source, warning) -> {
                    throw new BusinessException(PerformanceImageErrorCode.INVALID_FORMAT);
                });
                reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }
}
