package com.zari.ticket.api.dto;

public enum TicketStatus {
    VALID, // 유효
    EXCHANGE_PENDING, // 교환 대기
    EXCHANGED, // 교환으로 무효
    CANCELED // 예매 취소
}
