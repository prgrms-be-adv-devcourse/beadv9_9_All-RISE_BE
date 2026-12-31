package com.zari.order.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.zari.common.exception.BusinessException;
import com.zari.order.application.port.PerformancePort;
import com.zari.order.application.port.SeatPort;
import com.zari.order.application.port.SeatPort.HoldKey;
import com.zari.order.application.port.SellerPort;
import com.zari.order.domain.entity.Cart;
import com.zari.order.domain.entity.CartItem;
import com.zari.order.domain.entity.OrderItem;
import com.zari.order.domain.exception.OrderErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderSnapshotFactoryTest {

    @Mock private SeatPort seatPort;

    @Mock private PerformancePort performancePort;

    @Mock private SellerPort sellerPort;

    private OrderSnapshotFactory orderSnapshotFactory;

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-01-01T12:00:00Z"), ZoneOffset.UTC);

    private static final LocalDateTime NOW = LocalDateTime.now(CLOCK);

    private static final Long USER_ID = 1L;

    private CartItem cartItem;

    @BeforeEach
    void setUp() {
        orderSnapshotFactory =
                new OrderSnapshotFactory(seatPort, performancePort, sellerPort, CLOCK);

        Cart cart = new Cart(USER_ID);

        cartItem = cart.addItem(100L, UUID.randomUUID(), NOW.minusMinutes(1));
    }

    // 테스트용 좌석 상세 정보
    private SeatPort.Detail createSeatDetail(long price, LocalDateTime expiresAt, boolean active) {
        return new SeatPort.Detail(10L, 20L, "VIP", price, expiresAt, active, null);
    }

    // 테스트용 공연 상세 정보
    private PerformancePort.ScheduleDetail createScheduleDetail() {
        return new PerformancePort.ScheduleDetail(
                30L,
                "테스트 공연",
                10L,
                NOW.plusDays(7),
                4,
                40L,
                "테스트 공연장",
                NOW.minusDays(1),
                NOW.plusDays(1));
    }

    // 좌석 정보 조회 설정
    private void mockSeat(SeatPort.Detail detail) {
        HoldKey key = new HoldKey(cartItem.getScheduleSeatId(), cartItem.getHoldId());

        when(seatPort.describe(USER_ID, List.of(key))).thenReturn(Map.of(100L, detail));
    }

    // 공연 및 판매자 정보 조회 설정
    private void mockPerformanceAndSeller() {
        when(performancePort.findScheduleDetails(Set.of(10L)))
                .thenReturn(Map.of(10L, createScheduleDetail()));

        when(performancePort.findSeatLabels(Set.of(20L))).thenReturn(Map.of(20L, "A열 1번"));

        when(sellerPort.findSellerNames(Set.of(40L))).thenReturn(Map.of(40L, "테스트 판매자"));
    }

    @Test
    @DisplayName("예매 시작 시각 이전에는 예매할 수 없다")
    void rejectBeforeBookingStart() {
        PerformancePort.ScheduleDetail schedule =
                new PerformancePort.ScheduleDetail(
                        30L,
                        "테스트 공연",
                        10L,
                        NOW.plusDays(7),
                        4,
                        40L,
                        "테스트 공연장",
                        NOW.plusSeconds(1),
                        NOW.plusDays(1));

        BusinessException exception =
                assertThrows(BusinessException.class, () -> schedule.validateBookingPeriod(NOW));

        assertEquals(OrderErrorCode.BOOKING_NOT_STARTED, exception.getErrorCode());
    }

    @Test
    @DisplayName("예매 시작 시각과 현재 시각이 같으면 예매할 수 있다")
    void allowAtBookingStart() {
        PerformancePort.ScheduleDetail schedule =
                new PerformancePort.ScheduleDetail(
                        30L,
                        "테스트 공연",
                        10L,
                        NOW.plusDays(7),
                        4,
                        40L,
                        "테스트 공연장",
                        NOW,
                        NOW.plusDays(1));

        assertDoesNotThrow(() -> schedule.validateBookingPeriod(NOW));
    }

    @Test
    @DisplayName("예매 종료 시각과 현재 시각이 같으면 예매할 수 없다")
    void rejectAtBookingEnd() {
        PerformancePort.ScheduleDetail schedule =
                new PerformancePort.ScheduleDetail(
                        30L,
                        "테스트 공연",
                        10L,
                        NOW.plusDays(7),
                        4,
                        40L,
                        "테스트 공연장",
                        NOW.minusDays(1),
                        NOW);

        BusinessException exception =
                assertThrows(BusinessException.class, () -> schedule.validateBookingPeriod(NOW));

        assertEquals(OrderErrorCode.BOOKING_CLOSED, exception.getErrorCode());
    }

    @Test
    @DisplayName("좌석 선점이 유효하더라도 예매가 종료되면 주문 생성에 실패한다")
    void rejectBookingClosedWithActiveHold() {
        mockSeat(createSeatDetail(50000L, NOW.plusMinutes(5), true));

        PerformancePort.ScheduleDetail schedule =
                new PerformancePort.ScheduleDetail(
                        30L,
                        "테스트 공연",
                        10L,
                        NOW.plusDays(7),
                        4,
                        40L,
                        "테스트 공연장",
                        NOW.minusDays(1),
                        NOW.minusMinutes(3));

        when(performancePort.findScheduleDetails(Set.of(10L))).thenReturn(Map.of(10L, schedule));

        BusinessException exception =
                assertThrows(
                        BusinessException.class,
                        () -> orderSnapshotFactory.create(USER_ID, List.of(cartItem)));

        assertEquals(OrderErrorCode.BOOKING_CLOSED, exception.getErrorCode());
    }

    @Test
    @DisplayName("여러 회차 중 하나라도 예매가 종료되면 주문 전체 생성에 실패한다")
    void rejectOrderContainingClosedSchedule() {
        Cart cart = new Cart(USER_ID);

        CartItem first = cart.addItem(100L, UUID.randomUUID(), NOW);
        CartItem second = cart.addItem(101L, UUID.randomUUID(), NOW);

        List<HoldKey> keys =
                List.of(
                        new HoldKey(100L, first.getHoldId()),
                        new HoldKey(101L, second.getHoldId()));

        LocalDateTime expiresAt = NOW.plusMinutes(5);

        when(seatPort.describe(USER_ID, keys))
                .thenReturn(
                        Map.of(
                                100L,
                                new SeatPort.Detail(10L, 20L, "VIP", 50000L, expiresAt, true, null),
                                101L,
                                new SeatPort.Detail(
                                        11L, 21L, "VIP", 50000L, expiresAt, true, null)));

        when(performancePort.findScheduleDetails(Set.of(10L, 11L)))
                .thenReturn(
                        Map.of(
                                10L,
                                new PerformancePort.ScheduleDetail(
                                        30L,
                                        "공연 A",
                                        10L,
                                        NOW.plusDays(7),
                                        4,
                                        40L,
                                        "공연장 A",
                                        NOW.minusDays(1),
                                        NOW.plusDays(1)),
                                11L,
                                new PerformancePort.ScheduleDetail(
                                        31L,
                                        "공연 B",
                                        11L,
                                        NOW.plusDays(10),
                                        4,
                                        41L,
                                        "공연장 B",
                                        NOW.minusDays(1),
                                        NOW)));

        BusinessException exception =
                assertThrows(
                        BusinessException.class,
                        () -> orderSnapshotFactory.create(USER_ID, List.of(first, second)));

        assertEquals(OrderErrorCode.BOOKING_CLOSED, exception.getErrorCode());
    }

    @Test
    @DisplayName("선점 만료 시간이 지나면 주문 스냅샷 생성에 실패한다")
    void rejectExpiredSeat() {
        // given
        mockSeat(createSeatDetail(50000L, NOW.minusSeconds(1), true));

        // when
        BusinessException exception =
                assertThrows(
                        BusinessException.class,
                        () -> orderSnapshotFactory.create(USER_ID, List.of(cartItem)));

        // then
        assertEquals(OrderErrorCode.CART_ITEM_EXPIRED, exception.getErrorCode());

        verifyNoInteractions(performancePort, sellerPort);
    }

    @Test
    @DisplayName("현재 시각이 선점 만료 시각과 동일하면 만료 처리한다")
    void rejectSeatAtExactExpirationTime() {
        // given
        mockSeat(createSeatDetail(50000L, NOW, true));

        // when
        BusinessException exception =
                assertThrows(
                        BusinessException.class,
                        () -> orderSnapshotFactory.create(USER_ID, List.of(cartItem)));

        // then
        assertEquals(OrderErrorCode.CART_ITEM_EXPIRED, exception.getErrorCode());

        verifyNoInteractions(performancePort, sellerPort);
    }

    @Test
    @DisplayName("선점 만료 직전에는 주문 스냅샷을 생성할 수 있다")
    void allowSeatBeforeExpiration() {
        // given
        mockSeat(createSeatDetail(50000L, NOW.plusNanos(1), true));
        mockPerformanceAndSeller();

        // when
        List<OrderItem.Snapshot> snapshots =
                orderSnapshotFactory.create(USER_ID, List.of(cartItem));

        // then
        assertEquals(1, snapshots.size());
    }

    @Test
    @DisplayName("유효하지 않은 좌석 선점으로 주문할 수 없다")
    void rejectInvalidHold() {
        // given
        mockSeat(createSeatDetail(50000L, null, false));

        // when
        BusinessException exception =
                assertThrows(
                        BusinessException.class,
                        () -> orderSnapshotFactory.create(USER_ID, List.of(cartItem)));

        // then
        assertEquals(OrderErrorCode.ORDER_INVALID_HOLD, exception.getErrorCode());

        verifyNoInteractions(performancePort, sellerPort);
    }

    @Test
    @DisplayName("좌석 가격이 음수이면 스냅샷 생성에 실패한다")
    void rejectNegativePrice() {
        // given
        mockSeat(createSeatDetail(-1000L, NOW.plusMinutes(5), true));

        // when
        BusinessException exception =
                assertThrows(
                        BusinessException.class,
                        () -> orderSnapshotFactory.create(USER_ID, List.of(cartItem)));

        // then
        assertEquals(OrderErrorCode.ORDER_INVALID_PRICE, exception.getErrorCode());

        verifyNoInteractions(performancePort, sellerPort);
    }

    @Test
    @DisplayName("여러 좌석 중 하나라도 선점이 만료되면 전체 스냅샷 생성에 실패한다")
    void rejectEntireOrderWhenOneSeatExpired() {
        // given
        Cart cart = new Cart(USER_ID);

        CartItem firstItem = cart.addItem(100L, UUID.randomUUID(), NOW.minusMinutes(1));

        CartItem secondItem = cart.addItem(101L, UUID.randomUUID(), NOW.minusMinutes(5));

        List<HoldKey> holdKeys =
                List.of(
                        new HoldKey(100L, firstItem.getHoldId()),
                        new HoldKey(101L, secondItem.getHoldId()));

        when(seatPort.describe(USER_ID, holdKeys))
                .thenReturn(
                        Map.of(
                                100L, createSeatDetail(50000L, NOW.plusMinutes(3), true),
                                101L, createSeatDetail(30000L, NOW.minusSeconds(1), true)));

        // when
        BusinessException exception =
                assertThrows(
                        BusinessException.class,
                        () -> orderSnapshotFactory.create(USER_ID, List.of(firstItem, secondItem)));

        // then
        assertEquals(OrderErrorCode.CART_ITEM_EXPIRED, exception.getErrorCode());

        verifyNoInteractions(performancePort, sellerPort);
    }

    @Test
    @DisplayName("공연 정보가 누락되면 스냅샷 생성에 실패한다")
    void rejectMissingSchedule() {
        // given
        mockSeat(createSeatDetail(50000L, NOW.plusMinutes(5), true));

        when(performancePort.findScheduleDetails(Set.of(10L))).thenReturn(Map.of());

        // when & then
        assertThrows(
                IllegalStateException.class,
                () -> orderSnapshotFactory.create(USER_ID, List.of(cartItem)));

        verifyNoInteractions(sellerPort);
    }

    @Test
    @DisplayName("공연장 좌석명이 누락되면 스냅샷 생성에 실패한다")
    void rejectMissingSeatLabel() {
        // given
        mockSeat(createSeatDetail(50000L, NOW.plusMinutes(5), true));

        when(performancePort.findScheduleDetails(Set.of(10L)))
                .thenReturn(Map.of(10L, createScheduleDetail()));

        when(performancePort.findSeatLabels(Set.of(20L))).thenReturn(Map.of());

        // when & then
        assertThrows(
                IllegalStateException.class,
                () -> orderSnapshotFactory.create(USER_ID, List.of(cartItem)));

        verifyNoInteractions(sellerPort);
    }

    @Test
    @DisplayName("여러 공연과 판매자의 좌석 정보를 일괄 조회하여 스냅샷을 생성한다")
    void createSnapshotsForMultiplePerformances() {
        // given
        Cart cart = new Cart(USER_ID);

        CartItem first = cart.addItem(100L, UUID.randomUUID(), NOW);
        CartItem second = cart.addItem(101L, UUID.randomUUID(), NOW);
        CartItem third = cart.addItem(102L, UUID.randomUUID(), NOW);

        List<HoldKey> holdKeys =
                List.of(
                        new HoldKey(100L, first.getHoldId()),
                        new HoldKey(101L, second.getHoldId()),
                        new HoldKey(102L, third.getHoldId()));

        LocalDateTime expiresAt = NOW.plusMinutes(5);

        when(seatPort.describe(USER_ID, holdKeys))
                .thenReturn(
                        Map.of(
                                100L,
                                        new SeatPort.Detail(
                                                10L, 20L, "VIP", 50000L, expiresAt, true, null),
                                101L,
                                        new SeatPort.Detail(
                                                10L, 21L, "R", 30000L, expiresAt, true, null),
                                102L,
                                        new SeatPort.Detail(
                                                11L, 22L, "VIP", 70000L, expiresAt, true, null)));

        when(performancePort.findScheduleDetails(Set.of(10L, 11L)))
                .thenReturn(
                        Map.of(
                                10L,
                                new PerformancePort.ScheduleDetail(
                                        30L,
                                        "공연 A",
                                        10L,
                                        NOW.plusDays(7),
                                        4,
                                        40L,
                                        "공연장 A",
                                        NOW.minusDays(1),
                                        NOW.plusDays(1)),
                                11L,
                                new PerformancePort.ScheduleDetail(
                                        31L,
                                        "공연 B",
                                        11L,
                                        NOW.plusDays(10),
                                        4,
                                        41L,
                                        "공연장 B",
                                        NOW.minusDays(1),
                                        NOW.plusDays(1))));

        when(performancePort.findSeatLabels(Set.of(20L, 21L, 22L)))
                .thenReturn(
                        Map.of(
                                20L, "A열 1번",
                                21L, "A열 2번",
                                22L, "B열 1번"));

        when(sellerPort.findSellerNames(Set.of(40L, 41L)))
                .thenReturn(
                        Map.of(
                                40L, "판매자 A",
                                41L, "판매자 B"));

        // when
        List<OrderItem.Snapshot> snapshots = orderSnapshotFactory.create(USER_ID, cart.getItems());

        // then
        assertEquals(3, snapshots.size());

        assertAll(
                () -> assertEquals("공연 A", snapshots.get(0).performanceTitle()),
                () -> assertEquals("공연 A", snapshots.get(1).performanceTitle()),
                () -> assertEquals("공연 B", snapshots.get(2).performanceTitle()),
                () -> assertEquals("판매자 A", snapshots.get(0).sellerName()),
                () -> assertEquals("판매자 A", snapshots.get(1).sellerName()),
                () -> assertEquals("판매자 B", snapshots.get(2).sellerName()),
                () -> assertEquals("A열 1번", snapshots.get(0).seatLabel()),
                () -> assertEquals("A열 2번", snapshots.get(1).seatLabel()),
                () -> assertEquals("B열 1번", snapshots.get(2).seatLabel()),
                () -> assertEquals(50000L, snapshots.get(0).price()),
                () -> assertEquals(30000L, snapshots.get(1).price()),
                () -> assertEquals(70000L, snapshots.get(2).price()));

        // 외부 도메인 일괄 조회 검증
        verify(seatPort, times(1)).describe(eq(USER_ID), anyList());
        verify(performancePort, times(1)).findScheduleDetails(anySet());
        verify(performancePort, times(1)).findSeatLabels(anySet());
        verify(sellerPort, times(1)).findSellerNames(anySet());
    }
}
