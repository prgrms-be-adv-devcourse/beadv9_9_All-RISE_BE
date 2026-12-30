package com.zari.order.domain.entity;

import com.zari.common.exception.BusinessException;
import com.zari.order.domain.enums.OrderStatus;
import com.zari.order.domain.exception.OrderErrorCode;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity(name = "ZariOrder")
@Table(name = "orders")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_number", nullable = false, unique = true, length = 50)
    private String orderNumber;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "total_amount", nullable = false)
    private Long totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private OrderStatus status = OrderStatus.PENDING;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 100)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, length = 64, updatable = false)
    private String requestHash;

    @Column(name = "failure_code", length = 50)
    private String failureCode;

    @Column(name = "compensation_status", length = 20)
    private String compensationStatus;

    @Column(name = "retry_count", nullable = false)
    private Integer retryCount = 0;

    @Column(name = "next_retry_at")
    private LocalDateTime nextRetryAt;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "canceled_at")
    private LocalDateTime canceledAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.PERSIST)
    private List<OrderItem> items = new ArrayList<>();

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public Order(
            String orderNumber,
            Long userId,
            String idempotencyKey,
            String requestHash,
            List<OrderItem.Snapshot> seats) {
        this.orderNumber = Objects.requireNonNull(orderNumber);
        this.userId = Objects.requireNonNull(userId);
        this.idempotencyKey = Objects.requireNonNull(idempotencyKey);
        this.requestHash = Objects.requireNonNull(requestHash);

        if (seats == null || seats.isEmpty()) {
            throw new BusinessException(OrderErrorCode.ORDER_EMPTY);
        }

        Set<Long> seatIds = new HashSet<>();
        long total = 0;

        for (OrderItem.Snapshot seat : seats) {
            if (!seatIds.add(seat.scheduleSeatId())) {
                throw new BusinessException(OrderErrorCode.ORDER_ITEM_DUPLICATED);
            }

            items.add(new OrderItem(this, seat));
            total = Math.addExact(total, seat.price());
        }

        this.totalAmount = total;
    }

    // 최초 주문 요청과 재요청의 내용이 동일한지 검증
    public void validateRequestHash(String requestHash) {
        if (!this.requestHash.equals(requestHash)) {
            throw new BusinessException(OrderErrorCode.IDEMPOTENCY_KEY_CONFLICT);
        }
    }
}
