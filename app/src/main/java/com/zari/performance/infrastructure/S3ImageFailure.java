package com.zari.performance.infrastructure;

import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import javax.net.ssl.SSLException;
import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.core.exception.ApiCallAttemptTimeoutException;
import software.amazon.awssdk.core.exception.ApiCallTimeoutException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.exception.SdkServiceException;

@Slf4j
public final class S3ImageFailure {
    private S3ImageFailure() {}

    // SDK 메시지와 스택 트레이스에는 객체 경로나 서명 정보가 포함될 수 있다.
    public static void logFailure(String operation, SdkException e) {
        if (e instanceof SdkServiceException service) {
            log.error(
                    "이미지 S3 처리 실패 operation={} status={} requestId={}",
                    operation,
                    service.statusCode(),
                    service.requestId());
            return;
        }
        log.error(
                "이미지 S3 처리 실패 operation={} reason={} type={}",
                operation,
                reason(e),
                e.getClass().getSimpleName());
    }

    private static String reason(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof CredentialResolutionFailure) return "CREDENTIALS";
            if (cause instanceof UnknownHostException) return "DNS";
            if (cause instanceof SocketTimeoutException
                    || cause instanceof ApiCallTimeoutException
                    || cause instanceof ApiCallAttemptTimeoutException) return "TIMEOUT";
            if (cause instanceof SSLException) return "TLS";
            if (cause instanceof SocketException) return "NETWORK";
        }
        return "UNKNOWN";
    }

    static final class CredentialResolutionFailure extends RuntimeException {
        CredentialResolutionFailure(Throwable cause) {
            super("AWS 자격 증명 조회 실패", cause);
        }
    }
}
