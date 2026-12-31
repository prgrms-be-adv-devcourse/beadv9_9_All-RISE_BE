package com.zari.ticket.api.event;

import java.time.LocalDateTime;
import java.util.List;

// 이미 발급된 주문이면 새로 발급하지 않고 이 이벤트만 다시 보냄. orderItemId로 중복 확인 필요
// 처음 발급한 티켓만 보냄. 교환으로 새로 발급한 티켓과 취소된 티켓은 보내지 않음
public record TicketsIssuedEvent(Long orderId, LocalDateTime paidAt, List<IssuedTicket> tickets) {

    public record IssuedTicket(
            Long ticketId, Long orderItemId, Long performanceId, Long sellerId, Long price) {}
}
