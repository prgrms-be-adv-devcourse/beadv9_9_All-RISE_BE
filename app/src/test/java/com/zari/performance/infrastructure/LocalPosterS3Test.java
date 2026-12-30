package com.zari.performance.infrastructure;

import static com.zari.performance.domain.PerformanceImageType.POSTER;
import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

// 실제 S3에 작은 PNG 1개를 남긴다. 개발자 환경에서 명시적으로 실행할 때만 허용한다.
@EnabledIfEnvironmentVariable(named = "ZARI_S3_SMOKE", matches = "true")
@EnabledIfEnvironmentVariable(named = "AWS_PROFILE", matches = "zari")
class LocalPosterS3Test {
    @Test
    void uploadAndReadPrivatePoster() throws Exception {
        var settings =
                new PerformanceImageS3Config.Settings(
                        "team03-zari-s3",
                        "ap-northeast-2",
                        Map.of(POSTER, "dev/performances/posters/smoke"),
                        Duration.ofHours(2));
        var config = new PerformanceImageS3Config();
        try (var credentials = config.performanceImageCredentials();
                var client = config.performanceImageClient(settings, credentials);
                var signer = config.performanceImagePresigner(settings);
                var http = HttpClient.newHttpClient()) {
            var storage =
                    new S3PerformanceImageStorage(
                            client,
                            config.performanceImageUrls(credentials, signer, settings),
                            settings);
            var data = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png", data);
            String key =
                    storage.upload(
                            POSTER, 1, S3PerformanceImageStorage.Format.PNG, data.toByteArray());
            assertThat(storage.isOwnedImage(POSTER, 1, key)).isTrue();
            assertThat(storage.isOwnedImage(POSTER, 2, key)).isFalse();
            String signed = storage.imageUrl(POSTER, key);
            assertThat(signed.contains("X-Amz-Expires=7200&")).isTrue();
            var response = fetch(http, signed);
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.headers().firstValue("Cache-Control"))
                    .contains("private, max-age=3600, must-revalidate");
            assertThat(response.body()).isEqualTo(data.toByteArray());
            assertThat(fetch(http, signed.substring(0, signed.indexOf('?'))).statusCode())
                    .isEqualTo(403);
        }
    }

    private HttpResponse<byte[]> fetch(HttpClient http, String url) throws Exception {
        var request =
                HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(15))
                        .GET()
                        .build();
        return http.send(request, HttpResponse.BodyHandlers.ofByteArray());
    }
}
