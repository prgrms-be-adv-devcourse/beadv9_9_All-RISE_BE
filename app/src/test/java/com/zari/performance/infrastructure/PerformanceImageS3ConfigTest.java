package com.zari.performance.infrastructure;

import static com.zari.performance.domain.PerformanceImageType.POSTER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.services.s3.S3Client;

@SpringJUnitConfig(PerformanceImageS3Config.class)
@TestPropertySource(
        properties = {
            "performance.images.bucket=test-posters",
            "performance.images.region=ap-northeast-2",
            "performance.images.url-ttl=2h"
        })
class PerformanceImageS3ConfigTest {
    @MockitoBean S3Client client;
    @MockitoBean DefaultCredentialsProvider credentials;
    @Autowired S3ImageUrls urls;

    @Test
    void signsWithoutReadingMockClientConfiguration() {
        when(credentials.resolveCredentials())
                .thenReturn(AwsBasicCredentials.create("test-role", "test"));

        assertThat(urls.get(POSTER, "poster.jpg")).contains("X-Amz-Credential=test-role");
        verify(client, never()).serviceClientConfiguration();
    }
}
