package com.zari.order.infrastructure.persistence;

import com.zari.order.domain.entity.Order;
import com.zari.order.domain.repository.OrderRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class OrderRepositoryAdapter implements OrderRepository {

    private final OrderJpaRepository orderJpaRepository;

    @Override
    public Order save(Order order) {
        return orderJpaRepository.save(order);
    }

    @Override
    public Optional<Order> findByIdAndUserId(Long orderId, Long userId) {
        return orderJpaRepository.findByIdAndUserId(orderId, userId);
    }

    @Override
    public Optional<Order> findByIdempotencyKeyAndUserId(String idempotencyKey, Long userId) {
        return orderJpaRepository.findByIdempotencyKeyAndUserId(idempotencyKey, userId);
    }

    @Override
    public List<Order> findHistoryByUserId(Long userId, int page, int size) {
        return orderJpaRepository.findByUserIdOrderByCreatedAtDescIdDesc(
                userId, PageRequest.of(page, size));
    }

    // 동일 회차에서 해당 회원이 결제 완료한 좌석 수 조회
    @Override
    public long countPurchasedSeats(Long userId, Long scheduleId) {
        return orderJpaRepository.countPurchasedSeats(userId, scheduleId);
    }
}
