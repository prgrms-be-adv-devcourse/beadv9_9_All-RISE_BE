package com.zari.ticket.api.event;

import java.time.LocalDateTime;
import java.util.List;

// 같은 주문으로 다시 올 수 있어 ticketId로 중복 확인 필요. 교환으로 새로 발급한 티켓은 보내지 않음
public record TicketsIssuedEvent(Long orderId, LocalDateTime paidAt, List<IssuedTicket> tickets) {

    public record IssuedTicket(
            Long ticketId, Long orderItemId, Long performanceId, Long sellerId, Long price) {}
}
