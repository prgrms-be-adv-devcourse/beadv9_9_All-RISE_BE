package com.zari.ticket.api.dto;

// cancelable은 티켓 상태만 본 값. 취소 기한은 주문이 확인
public record TicketSummary(
        Long ticketId, String ticketNumber, TicketStatus status, boolean cancelable) {}
