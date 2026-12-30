package com.zari.ticket.api;

import java.util.Set;

public interface TicketCommandApi {

    // 예매 취소 트랜잭션 안에서 호출. 교환 대기, 교환됨, 발급 전인 티켓이 하나라도 있으면 BusinessException
    void cancelByOrderItemIds(Set<Long> orderItemIds);
}
