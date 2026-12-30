package com.zari.order.application.dto;

import com.zari.order.domain.entity.Order;
import com.zari.order.domain.enums.OrderStatus;

public record CreateOrderResult(
        Long orderId, String orderNumber, Long totalAmount, OrderStatus status) {

    public static CreateOrderResult from(Order order) {
        return new CreateOrderResult(
                order.getId(), order.getOrderNumber(), order.getTotalAmount(), order.getStatus());
    }
}
