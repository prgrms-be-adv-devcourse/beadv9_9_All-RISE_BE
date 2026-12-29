package com.zari.order.domain.entity;

import com.zari.order.domain.enums.OrderItemStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(
        name = "order_items",
        uniqueConstraints = @UniqueConstraint(columnNames = {"order_id", "schedule_seat_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @Column(name = "schedule_seat_id", nullable = false)
    private Long scheduleSeatId;

    @Column(name = "performance_id", nullable = false)
    private Long performanceId;

    @Column(name = "schedule_id", nullable = false)
    private Long scheduleId;

    @Column(name = "seller_id", nullable = false)
    private Long sellerId;

    @Column(name = "performance_title", nullable = false, length = 200)
    private String performanceTitle;

    @Column(name = "seller_name", nullable = false, length = 100)
    private String sellerName;

    @Column(name = "venue_name", nullable = false, length = 150)
    private String venueName;

    @Column(name = "schedule_start_at", nullable = false)
    private LocalDateTime scheduleStartAt;

    @Column(name = "seat_label", nullable = false, length = 150)
    private String seatLabel;

    @Column(name = "seat_grade", nullable = false, length = 30)
    private String seatGrade;

    @Column(name = "price", nullable = false)
    private Long price;

    @Column(name = "commission_rate", nullable = false, precision = 5, scale = 4)
    private BigDecimal commissionRate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private OrderItemStatus status = OrderItemStatus.PENDING;

    @Column(name = "hold_id", nullable = false, updatable = false)
    private UUID holdId;

    @Column(name = "cancellation_id", length = 64)
    private String cancellationId;

    @Column(name = "refund_amount")
    private Long refundAmount;

    @Column(name = "canceled_at")
    private LocalDateTime canceledAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    OrderItem(Order order, Snapshot seat) {
        this.order = Objects.requireNonNull(order);
        if (seat.price() < 0) {
            throw new IllegalArgumentException("좌석 가격은 음수일 수 없습니다.");
        }
        this.scheduleSeatId = Objects.requireNonNull(seat.scheduleSeatId());
        this.holdId = Objects.requireNonNull(seat.holdId());
        this.performanceId = Objects.requireNonNull(seat.performanceId());
        this.scheduleId = Objects.requireNonNull(seat.scheduleId());
        this.sellerId = Objects.requireNonNull(seat.sellerId());
        this.performanceTitle = Objects.requireNonNull(seat.performanceTitle());
        this.sellerName = Objects.requireNonNull(seat.sellerName());
        this.venueName = Objects.requireNonNull(seat.venueName());
        this.scheduleStartAt = Objects.requireNonNull(seat.scheduleStartAt());
        this.seatLabel = Objects.requireNonNull(seat.seatLabel());
        this.seatGrade = Objects.requireNonNull(seat.seatGrade());
        this.price = Objects.requireNonNull(seat.price());
        this.commissionRate = Objects.requireNonNull(seat.commissionRate());
    }

    public record Snapshot(
            Long scheduleSeatId,
            UUID holdId,
            Long performanceId,
            Long scheduleId,
            Long sellerId,
            String performanceTitle,
            String sellerName,
            String venueName,
            LocalDateTime scheduleStartAt,
            String seatLabel,
            String seatGrade,
            Long price,
            BigDecimal commissionRate) {}
}
