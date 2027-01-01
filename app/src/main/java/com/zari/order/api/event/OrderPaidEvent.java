package com.zari.order.api.event;

import java.time.LocalDateTime;
import java.util.List;

// 결제 완료 트랜잭션 안에서 발행. 다시 발행할 때도 같음 (트랜잭션 밖이면 티켓이 발급되지 않음)
public record OrderPaidEvent(
        Long orderId, String orderNumber, Long userId, LocalDateTime paidAt, List<Item> items) {

    public record Item(
            Long orderItemId,
            Long performanceId,
            Long scheduleId,
            Long scheduleSeatId,
            Long sellerId,
            String performanceTitle,
            String sellerName,
            String venueName,
            LocalDateTime scheduleStartAt,
            String seatLabel,
            String seatGrade,
            Long price) {}
}
