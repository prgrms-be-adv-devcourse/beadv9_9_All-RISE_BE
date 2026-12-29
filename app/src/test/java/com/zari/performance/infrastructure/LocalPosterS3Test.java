package com.zari.performance.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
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
                new PosterS3Config.Settings(
                        "team03-zari-s3",
                        "ap-northeast-2",
                        "dev/performances/posters/smoke",
                        Duration.ofMinutes(2));
        var config = new PosterS3Config();
        try (var client = config.posterS3Client(settings);
                var signer = config.posterPresigner(settings);
                var http = HttpClient.newHttpClient()) {
            var storage = new S3PosterStorage(client, signer, settings);
            var data = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png", data);
            String key = storage.upload(1, S3PosterStorage.Format.PNG, data.toByteArray());
            assertThat(storage.isOwnedPoster(1, key)).isTrue();
            assertThat(storage.isOwnedPoster(2, key)).isFalse();
            String signed = storage.posterUrl(key);
            var response = fetch(http, signed);
            assertThat(response.statusCode()).isEqualTo(200);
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
