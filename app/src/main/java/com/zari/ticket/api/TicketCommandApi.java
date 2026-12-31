package com.zari.ticket.api;

import java.util.Set;

public interface TicketCommandApi {

    // 예매 취소 트랜잭션 안에서 호출. 교환 대기, 교환됨, 발급 전인 티켓이 하나라도 있으면 BusinessException
    // 발급 전이면 오류 코드를 따로 둠. 결제 API를 다시 불러 발급되면 취소할 수 있음
    void cancelByOrderItemIds(Set<Long> orderItemIds);
}
