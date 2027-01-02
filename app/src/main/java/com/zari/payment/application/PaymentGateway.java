package com.zari.payment.application;

/** 외부 결제 대행사(PG). 충전 로직이 토스 API 형식에 묶이지 않게 나눈다. */
public interface PaymentGateway {

    /** 결제 승인을 요청한다. 같은 충전 번호로 다시 불러도 PG에서 한 번만 승인된다. */
    ConfirmResult confirm(String paymentKey, String chargeNumber, long amount);

    enum ConfirmResult {
        APPROVED,
        /** 확실히 승인되지 않았다. 돈이 나가지 않았다. */
        REJECTED,
        /** 승인됐는지 알 수 없다. 돈이 나갔을 수도 있다. */
        UNKNOWN
    }
}
