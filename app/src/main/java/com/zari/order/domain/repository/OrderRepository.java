package com.zari.order.domain.repository;

import com.zari.order.domain.entity.Order;
import java.util.List;
import java.util.Optional;

public interface OrderRepository {

    Order save(Order order);

    Optional<Order> findByIdAndUserId(Long orderId, Long userId);

    Optional<Order> findByIdempotencyKeyAndUserId(String idempotencyKey, Long userId);

    List<Order> findHistoryByUserId(Long userId, int page, int size);

    long countPurchasedSeats(Long userId, Long scheduleId);
}
