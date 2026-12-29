package com.zari.seat.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ScheduleSeatTest {

    @Test
    @DisplayName("회차 좌석을 생성하면 예매 가능 상태이고 선점·주문 정보가 없다")
    void create() {
        // when
        ScheduleSeat seat = ScheduleSeat.create(10L, 1L, 100L, "VIP", 170_000L);

        // then
        assertThat(seat.getStatus()).isEqualTo(ScheduleSeatStatus.AVAILABLE);
        assertThat(seat.getScheduleId()).isEqualTo(10L);
        assertThat(seat.getVenueSeatId()).isEqualTo(1L);
        assertThat(seat.getVenueSectionId()).isEqualTo(100L);
        assertThat(seat.getGrade()).isEqualTo("VIP");
        assertThat(seat.getPrice()).isEqualTo(170_000L);
        assertThat(seat.getHoldId()).isNull();
        assertThat(seat.getHeldByUserId()).isNull();
        assertThat(seat.getHeldAt()).isNull();
        assertThat(seat.getHoldExpiresAt()).isNull();
        assertThat(seat.getOrderId()).isNull();
        assertThat(seat.getPayingStartedAt()).isNull();
    }

    @Test
    @DisplayName("가격이 음수이면 생성할 수 없다")
    void createWithNegativePrice() {
        // when, then
        assertThatThrownBy(() -> ScheduleSeat.create(10L, 1L, 100L, "VIP", -1L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("구역, 등급, 가격이 모두 같으면 같은 명세다")
    void hasSameSpec() {
        // given
        ScheduleSeat seat = ScheduleSeat.create(10L, 1L, 100L, "VIP", 170_000L);

        // when, then
        assertThat(seat.hasSameSpec(100L, "VIP", 170_000L)).isTrue();
    }

    @Test
    @DisplayName("구역, 등급, 가격 중 하나라도 다르면 다른 명세다")
    void hasDifferentSpec() {
        // given
        ScheduleSeat seat = ScheduleSeat.create(10L, 1L, 100L, "VIP", 170_000L);

        // when, then
        assertThat(seat.hasSameSpec(101L, "VIP", 170_000L)).isFalse();
        assertThat(seat.hasSameSpec(100L, "R", 170_000L)).isFalse();
        assertThat(seat.hasSameSpec(100L, "VIP", 150_000L)).isFalse();
    }
}
