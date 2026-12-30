package com.zari.ticket.api;

import com.zari.ticket.api.dto.TicketSummary;
import java.util.Map;
import java.util.Set;

public interface TicketQueryApi {

    // 키는 주문 항목 ID. 발급 전이면 결과에 없고, 교환했으면 처음 발급한 티켓(EXCHANGED)이 나옴
    Map<Long, TicketSummary> findByOrderItemIds(Set<Long> orderItemIds);
}
