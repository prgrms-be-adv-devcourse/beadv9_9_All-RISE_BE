package com.zari.performance;

import static com.zari.performance.domain.PerformanceImageType.POSTER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.zari.TestcontainersConfiguration;
import com.zari.common.auth.AuthUser;
import com.zari.common.auth.UserRole;
import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import com.zari.performance.application.PerformanceImageService;
import com.zari.performance.infrastructure.S3PerformanceImageStorage;
import com.zari.performance.infrastructure.S3PerformanceImageStorage.Format;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.services.s3.model.S3Exception;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class PosterUploadApiTest {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired PerformanceImageService images;
    @MockitoBean S3PerformanceImageStorage storage;
    private static final int LIMIT = 5 * 1024 * 1024;

    @BeforeEach
    void approved() {
        jdbc.update(
                """
                INSERT INTO users (id, email, password, name, phone, role, status, terms_version,
                    terms_agreed_at, age_confirmed_at, created_at, updated_at)
                VALUES (7, 'seller@example.com', 'encoded-password', '홍길동', '01012345678', 'SELLER',
                    'ACTIVE', 'v1.0', now(), now(), now(), now())
                """);
        jdbc.update(
                """
                INSERT INTO sellers (id, user_id, status, created_at, updated_at)
                VALUES (42, 7, 'ACTIVE', now(), now())
                """);
    }

    @AfterEach
    void cleanUpSeller() {
        // 외래키가 있어 sellers부터 지운다.
        jdbc.update("DELETE FROM sellers WHERE user_id = 7");
        jdbc.update("DELETE FROM users WHERE id = 7");
    }

    @ParameterizedTest
    @ValueSource(strings = {"jpg", "JPEG", "png"})
    void acceptsAllowedImages(String ext) throws Exception {
        Format format = ext.equals("png") ? Format.PNG : Format.JPEG;
        byte[] data = image(format.name());
        when(storage.upload(POSTER, 42L, format, data)).thenReturn("poster-key");
        var result = post("SELLER", "poster." + ext, data);
        assertThat(result.statusCode()).isEqualTo(201);
        assertThat(result.body()).contains("\"posterKey\":\"poster-key\"");
    }

    @Test
    void enforcesMultipartLimit() throws Exception {
        byte[] data = Arrays.copyOf(image("png"), LIMIT);
        when(storage.upload(eq(POSTER), eq(42L), eq(Format.PNG), any())).thenReturn("key");
        assertThat(post("SELLER", "poster.png", data).statusCode()).isEqualTo(201);
        var tooLarge = post("SELLER", "poster.png", new byte[LIMIT + 1]);
        assertThat(tooLarge.statusCode()).isEqualTo(413);
        assertThat(tooLarge.body()).contains("\"errNo\":2202");
        verify(storage, times(1)).upload(eq(POSTER), anyLong(), any(), any());
    }

    @Test
    void acceptsExactlyTwentyFiveMillionPixels() throws Exception {
        when(storage.upload(eq(POSTER), eq(42L), eq(Format.PNG), any())).thenReturn("key");
        assertThat(post("SELLER", "poster.png", binaryPng(5000, 5000)).statusCode()).isEqualTo(201);
        verify(storage).upload(eq(POSTER), eq(42L), eq(Format.PNG), any());
    }

    @Test
    void rejectsOversizedResolutionEvenWhenCompressedFileIsSmall() throws Exception {
        byte[] bytes = binaryPng(5001, 5000);
        assertThat(bytes.length).isLessThan(LIMIT);
        var response = post("SELLER", "poster.png", bytes);
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("\"errNo\":2205");
        verifyNoInteractions(storage);
    }

    // 1비트 이미지로 경계 해상도를 적은 메모리로 테스트한다.
    private byte[] binaryPng(int width, int height) throws Exception {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_BYTE_BINARY), "png", out);
        return out.toByteArray();
    }

    @Test
    void rejectsInvalidFilesBeforeUpload() throws Exception {
        byte[] png = image("png");
        assertThat(post("SELLER", "a.png", new byte[0]).statusCode()).isEqualTo(400);
        assertThat(post("SELLER", "a.png", png, png).statusCode()).isEqualTo(400);
        assertThat(post("SELLER", "a.gif", png).statusCode()).isEqualTo(400);
        assertThat(post("SELLER", "a.jpg", png).statusCode()).isEqualTo(400);
        assertThat(post("SELLER", "a.png", new byte[] {1, 2}).statusCode()).isEqualTo(400);
        assertThat(post("SELLER", "a.png", Arrays.copyOf(png, 35)).statusCode()).isEqualTo(400);
        verifyNoInteractions(storage);
    }

    @Test
    void requiresAuthenticatedApprovedSeller() throws Exception {
        byte[] png = image("png");
        assertThat(post(null, "p.png", png).statusCode()).isEqualTo(401);
        assertThat(post("BUYER", "p.png", png).statusCode()).isEqualTo(403);
        assertThat(post("ADMIN", "p.png", png).statusCode()).isEqualTo(403);
        verifyNoInteractions(storage);
    }

    @Test
    void directUploadRechecksSellerStatusBeforeReadingFile() {
        var user = new AuthUser(7L, UserRole.SELLER);
        var file = mock(MultipartFile.class);
        jdbc.update("UPDATE sellers SET status = 'SUSPENDED' WHERE user_id = 7");

        assertThatThrownBy(() -> images.uploadPoster(user, file))
                .isInstanceOfSatisfying(
                        BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CommonErrorCode.NO_PERMISSION));
        verifyNoInteractions(file, storage);
    }

    @Test
    void rejectsSuspendedSeller() throws Exception {
        jdbc.update("UPDATE sellers SET status = 'SUSPENDED' WHERE user_id = 7");
        assertForbiddenWithoutUpload();
    }

    @Test
    void rejectsSellerRoleWithoutSellerRecord() throws Exception {
        jdbc.update("DELETE FROM sellers WHERE user_id = 7");
        assertForbiddenWithoutUpload();
    }

    private void assertForbiddenWithoutUpload() throws Exception {
        var result = post("SELLER", "p.png", image("png"));
        assertThat(result.statusCode()).isEqualTo(403);
        assertThat(result.body()).contains("\"errNo\":14");
        verifyNoInteractions(storage);
    }

    @Test
    void neverReturnsKeyOnS3Error() throws Exception {
        when(storage.upload(eq(POSTER), anyLong(), any(), any()))
                .thenThrow(S3Exception.builder().statusCode(403).build());
        var result = post("SELLER", "p.png", image("png"));
        assertThat(result.statusCode()).isEqualTo(503);
        assertThat(result.body()).contains("\"errNo\":2204").doesNotContain("posterKey");
    }

    private byte[] image(String format) throws Exception {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), format, out);
        return out.toByteArray();
    }

    private HttpResponse<String> post(String role, String name, byte[]... files) throws Exception {
        var body = new ByteArrayOutputStream();
        for (byte[] bytes : files) {
            String part =
                    "--boundary47\r\nContent-Disposition: form-data; name=\"file\"; filename=\""
                            + name
                            + "\"\r\nContent-Type: application/octet-stream\r\n\r\n";
            body.write(part.getBytes(StandardCharsets.UTF_8));
            body.write(bytes);
            body.writeBytes("\r\n".getBytes(StandardCharsets.UTF_8));
        }
        body.writeBytes("--boundary47--\r\n".getBytes(StandardCharsets.UTF_8));
        var req =
                HttpRequest.newBuilder(
                                URI.create("http://localhost:" + port + "/performances/posters"))
                        .header("Content-Type", "multipart/form-data; boundary=boundary47")
                        .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()));
        if (role != null) req.header("X-User-Id", "7").header("X-User-Role", role);
        try (var client = HttpClient.newHttpClient()) {
            return client.send(req.build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
