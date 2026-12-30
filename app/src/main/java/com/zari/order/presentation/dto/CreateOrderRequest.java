package com.zari.order.presentation.dto;

import com.zari.order.application.dto.CreateOrderCommand;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;

public record CreateOrderRequest(
        @NotEmpty(message = "주문할 장바구니 항목이 필요합니다.") List<@NotNull @Positive Long> cartItemIds) {

    public CreateOrderCommand toCommand(Long userId, String idempotencyKey) {
        return new CreateOrderCommand(userId, cartItemIds, idempotencyKey);
    }
}
