package com.zari.payment.infrastructure.toss;

import com.zari.payment.application.PaymentGateway;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** 토스페이먼츠 결제 승인. 결제 키는 로그에 남기지 않는다. */
@Slf4j
@Component
class TossPaymentGateway implements PaymentGateway {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(30);
    private static final String APPROVED_STATUS = "DONE";

    // 4xx지만 거절이 아니라, 앞선 요청이 처리 중이거나 이미 승인됐다는 뜻이다
    private static final Set<String> NOT_REJECTED_CODES =
            Set.of("IDEMPOTENT_REQUEST_PROCESSING", "ALREADY_PROCESSED_PAYMENT");

    private final RestClient restClient;

    TossPaymentGateway(
            @Value("${zari.toss.base-url}") String baseUrl,
            @Value("${zari.toss.secret-key}") String secretKey) {
        if (secretKey.isBlank()) {
            throw new IllegalStateException("토스 시크릿 키가 비어 있습니다.");
        }
        JdkClientHttpRequestFactory requestFactory =
                new JdkClientHttpRequestFactory(
                        HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
        requestFactory.setReadTimeout(READ_TIMEOUT);
        this.restClient =
                RestClient.builder()
                        .baseUrl(baseUrl)
                        .requestFactory(requestFactory)
                        // 토스는 시크릿 키를 아이디로 쓰고 비밀번호는 비워 둔다
                        .defaultHeaders(headers -> headers.setBasicAuth(secretKey, ""))
                        .build();
    }

    @Override
    public ConfirmResult confirm(String paymentKey, String chargeNumber, long amount) {
        try {
            TossPayment payment =
                    restClient
                            .post()
                            .uri("/v1/payments/confirm")
                            .header("Idempotency-Key", chargeNumber)
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(new TossConfirmRequest(paymentKey, chargeNumber, amount))
                            .retrieve()
                            .body(TossPayment.class);
            return toResult(payment, chargeNumber);
        } catch (RestClientResponseException e) {
            return toResult(e, chargeNumber);
        } catch (RestClientException e) {
            log.warn("토스 승인 응답을 받지 못했습니다. chargeNumber={}", chargeNumber, e);
            return ConfirmResult.UNKNOWN;
        }
    }

    // 가상계좌처럼 아직 입금되지 않은 결제도 200으로 오기 때문에 상태까지 확인한다
    private ConfirmResult toResult(TossPayment payment, String chargeNumber) {
        if (payment != null && APPROVED_STATUS.equals(payment.status())) {
            return ConfirmResult.APPROVED;
        }
        log.warn(
                "토스 응답이 승인 완료 상태가 아닙니다. chargeNumber={}, status={}",
                chargeNumber,
                payment == null ? null : payment.status());
        return ConfirmResult.UNKNOWN;
    }

    private ConfirmResult toResult(RestClientResponseException e, String chargeNumber) {
        String code = errorCode(e);
        log.warn(
                "토스 승인 실패. chargeNumber={}, httpStatus={}, code={}",
                chargeNumber,
                e.getStatusCode().value(),
                code);
        boolean rejected =
                e.getStatusCode().is4xxClientError()
                        && code != null
                        && !NOT_REJECTED_CODES.contains(code);
        return rejected ? ConfirmResult.REJECTED : ConfirmResult.UNKNOWN;
    }

    // 토스 형식이 아닌 응답이면 거절인지 판단할 수 없어 null을 준다
    private String errorCode(RestClientResponseException e) {
        try {
            TossError error = e.getResponseBodyAs(TossError.class);
            return error == null ? null : error.code();
        } catch (RuntimeException parseFailure) {
            return null;
        }
    }

    private record TossConfirmRequest(String paymentKey, String orderId, long amount) {

        // HTTP 디버그 로그에 요청 객체가 찍혀도 결제 키가 보이지 않게 한다
        @Override
        public String toString() {
            return "TossConfirmRequest[orderId=" + orderId + ", amount=" + amount + "]";
        }
    }

    private record TossPayment(String status) {}

    private record TossError(String code) {}
}
