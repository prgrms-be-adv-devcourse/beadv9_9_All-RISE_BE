package com.zari.order.infrastructure.persistence;

import com.zari.order.domain.entity.Order;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderJpaRepository extends JpaRepository<Order, Long> {

    @EntityGraph(attributePaths = "items")
    Optional<Order> findByIdAndUserId(Long orderId, Long userId);

    @EntityGraph(attributePaths = "items")
    Optional<Order> findByIdempotencyKeyAndUserId(String idempotencyKey, Long userId);

    List<Order> findByUserIdOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);
}
