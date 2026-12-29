package com.zari.order.infrastructure.persistence;

import com.zari.order.domain.entity.Order;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderJpaRepository extends JpaRepository<Order, Long> {

    @EntityGraph(attributePaths = "items")
    Optional<Order> findByIdAndUserId(Long orderId, Long userId);

    @EntityGraph(attributePaths = "items")
    Optional<Order> findByIdempotencyKeyAndUserId(String idempotencyKey, Long userId);

    List<Order> findByUserIdOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);

    // 동일 회차에서 해당 회원이 결제 완료한 좌석 수 조회 (취소 좌석 제외)
    @Query(
            """
            SELECT COUNT(oi)
            FROM OrderItem oi
            JOIN oi.order o
            WHERE o.userId = :userId
              AND oi.scheduleId = :scheduleId
              AND oi.status = com.zari.order.domain.enums.OrderItemStatus.PAID
            """)
    long countPurchasedSeats(@Param("userId") Long userId, @Param("scheduleId") Long scheduleId);
}
