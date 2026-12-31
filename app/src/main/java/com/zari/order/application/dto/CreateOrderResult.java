package com.zari.order.application.dto;

import com.zari.order.domain.entity.Order;
import com.zari.order.domain.entity.OrderItem;
import com.zari.order.domain.enums.OrderStatus;
import java.time.LocalDateTime;
import java.util.List;

public record CreateOrderResult(
        Long orderId,
        String orderNumber,
        OrderStatus status,
        Long totalAmount,
        LocalDateTime holdExpiresAt,
        List<Item> items) {

    public static CreateOrderResult from(Order order) {
        return new CreateOrderResult(
                order.getId(),
                order.getOrderNumber(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getPaymentExpiresAt(),
                order.getItems().stream().map(Item::from).toList());
    }

    // 주문 좌석별 응답 정보
    public record Item(
            Long orderItemId,
            Long scheduleSeatId,
            String performanceTitle,
            LocalDateTime scheduleStartAt,
            String venueName,
            String seatLabel,
            String seatGrade,
            Long price) {

        private static Item from(OrderItem item) {
            return new Item(
                    item.getId(),
                    item.getScheduleSeatId(),
                    item.getPerformanceTitle(),
                    item.getScheduleStartAt(),
                    item.getVenueName(),
                    item.getSeatLabel(),
                    item.getSeatGrade(),
                    item.getPrice());
        }
    }
}
