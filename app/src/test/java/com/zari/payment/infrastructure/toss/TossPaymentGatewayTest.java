package com.zari.payment.infrastructure.toss;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import com.zari.payment.application.PaymentGateway.ConfirmResult;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

// 실제 토스 대신 내 컴퓨터에 띄운 서버로 요청 형식과 응답 해석을 확인한다
class TossPaymentGatewayTest {

    private static final String CHARGE_NUMBER = "CHG-20270102-7F3A9C21";

    private HttpServer server;
    private TossPaymentGateway gateway;
    private int responseStatus;
    private String responseBody;
    private String authorization;
    private String idempotencyKey;
    private String requestBody;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext(
                "/v1/payments/confirm",
                exchange -> {
                    authorization = exchange.getRequestHeaders().getFirst("Authorization");
                    idempotencyKey = exchange.getRequestHeaders().getFirst("Idempotency-Key");
                    requestBody =
                            new String(
                                    exchange.getRequestBody().readAllBytes(),
                                    StandardCharsets.UTF_8);
                    byte[] body = responseBody.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().add("Content-Type", "application/json");
                    exchange.sendResponseHeaders(responseStatus, body.length);
                    exchange.getResponseBody().write(body);
                    exchange.close();
                });
        server.start();
        String baseUrl =
                "http://"
                        + server.getAddress().getAddress().getHostAddress()
                        + ":"
                        + server.getAddress().getPort();
        gateway = new TossPaymentGateway(baseUrl, "test-secret");
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    @DisplayName("시크릿 키와 멱등 키를 헤더에 담고, 충전 번호를 orderId로 보낸다")
    void request() {
        // given
        givenResponse(200, "{\"status\": \"DONE\", \"method\": \"계좌이체\"}");

        // when
        ConfirmResult result = gateway.confirm("pay-key", CHARGE_NUMBER, 50_000L);

        // then
        assertThat(result).isEqualTo(ConfirmResult.APPROVED);
        assertThat(authorization)
                .isEqualTo(
                        "Basic "
                                + Base64.getEncoder()
                                        .encodeToString(
                                                "test-secret:".getBytes(StandardCharsets.UTF_8)));
        assertThat(idempotencyKey).isEqualTo(CHARGE_NUMBER);
        assertThat(requestBody)
                .contains("\"paymentKey\":\"pay-key\"")
                .contains("\"orderId\":\"" + CHARGE_NUMBER + "\"")
                .contains("\"amount\":50000");
    }

    @Test
    @DisplayName("200이어도 입금 대기 상태면 승인으로 보지 않는다")
    void notDone() {
        // given
        givenResponse(200, "{\"status\": \"WAITING_FOR_DEPOSIT\"}");

        // when
        ConfirmResult result = gateway.confirm("pay-key", CHARGE_NUMBER, 50_000L);

        // then
        assertThat(result).isEqualTo(ConfirmResult.UNKNOWN);
    }

    @ParameterizedTest(name = "{0} {1} -> {2}")
    @CsvSource({
        "400, INVALID_REQUEST, REJECTED",
        "403, REJECT_ACCOUNT_PAYMENT, REJECTED",
        "400, ALREADY_PROCESSED_PAYMENT, UNKNOWN",
        "409, IDEMPOTENT_REQUEST_PROCESSING, UNKNOWN",
        "500, FAILED_INTERNAL_SYSTEM_PROCESSING, UNKNOWN"
    })
    @DisplayName("확실한 거절만 REJECTED로 보고, 승인됐을 수도 있는 오류는 UNKNOWN으로 본다")
    void error(int status, String code, ConfirmResult expected) {
        // given
        givenResponse(status, "{\"code\": \"" + code + "\", \"message\": \"안내\"}");

        // when
        ConfirmResult result = gateway.confirm("pay-key", CHARGE_NUMBER, 50_000L);

        // then
        assertThat(result).isEqualTo(expected);
    }

    @Test
    @DisplayName("토스 형식이 아닌 오류 응답은 거절로 단정하지 않는다")
    void unreadableError() {
        // given
        givenResponse(403, "<html>Forbidden</html>");

        // when
        ConfirmResult result = gateway.confirm("pay-key", CHARGE_NUMBER, 50_000L);

        // then
        assertThat(result).isEqualTo(ConfirmResult.UNKNOWN);
    }

    @Test
    @DisplayName("토스에 연결하지 못하면 UNKNOWN으로 본다")
    void connectionFailed() {
        // given
        server.stop(0);

        // when
        ConfirmResult result = gateway.confirm("pay-key", CHARGE_NUMBER, 50_000L);

        // then
        assertThat(result).isEqualTo(ConfirmResult.UNKNOWN);
    }

    @Test
    @DisplayName("시크릿 키가 비어 있으면 만들 수 없다")
    void blankSecretKey() {
        assertThatThrownBy(() -> new TossPaymentGateway("http://localhost", " "))
                .isInstanceOf(IllegalStateException.class);
    }

    private void givenResponse(int status, String body) {
        this.responseStatus = status;
        this.responseBody = body;
    }
}
