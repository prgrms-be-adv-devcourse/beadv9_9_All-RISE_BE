package com.zari.seat.domain;

import com.zari.common.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "schedule_seats",
        uniqueConstraints = @UniqueConstraint(columnNames = {"schedule_id", "venue_seat_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ScheduleSeat extends BaseTimeEntity {

    public static final int GRADE_MAX_LENGTH = 30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long scheduleId;

    @Column(nullable = false)
    private Long venueSeatId;

    @Column(nullable = false)
    private Long venueSectionId;

    @Column(nullable = false, length = GRADE_MAX_LENGTH)
    private String grade;

    @Column(nullable = false)
    private Long price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ScheduleSeatStatus status;

    private UUID holdId;
    private Long heldByUserId;
    private LocalDateTime heldAt;
    private LocalDateTime holdExpiresAt;
    private Long orderId;
    private LocalDateTime payingStartedAt;

    private ScheduleSeat(
            Long scheduleId, Long venueSeatId, Long venueSectionId, String grade, Long price) {
        this.scheduleId = scheduleId;
        this.venueSeatId = venueSeatId;
        this.venueSectionId = venueSectionId;
        this.grade = grade;
        this.price = price;
        this.status = ScheduleSeatStatus.AVAILABLE;
    }

    public static ScheduleSeat create(
            Long scheduleId, Long venueSeatId, Long venueSectionId, String grade, Long price) {
        Objects.requireNonNull(scheduleId, "scheduleId");
        Objects.requireNonNull(venueSeatId, "venueSeatId");
        Objects.requireNonNull(venueSectionId, "venueSectionId");
        Objects.requireNonNull(grade, "grade");
        Objects.requireNonNull(price, "price");
        if (price < 0) {
            throw new IllegalArgumentException("price must not be negative: " + price);
        }
        return new ScheduleSeat(scheduleId, venueSeatId, venueSectionId, grade, price);
    }

    /** 공연이 넘겨준 명세가 같은지 본다. 상태와 선점 정보는 좌석이 스스로 바꾸는 값이라 비교하지 않는다. */
    public boolean hasSameSpec(Long venueSectionId, String grade, Long price) {
        return this.venueSectionId.equals(venueSectionId)
                && this.grade.equals(grade)
                && this.price.equals(price);
    }
}
