package com.zari.order.domain.entity;

import static org.junit.jupiter.api.Assertions.*;

import com.zari.common.crypto.HashUtils;
import com.zari.common.exception.BusinessException;
import com.zari.order.domain.enums.OrderItemStatus;
import com.zari.order.domain.enums.OrderStatus;
import com.zari.order.domain.exception.OrderErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OrderDomainTest {

    private static final LocalDateTime START = LocalDateTime.of(2027, 1, 1, 18, 0);

    private static final String REQUEST_HASH = HashUtils.sha256("10,20");

    @Test
    @DisplayName("주문 생성 시 주문과 주문 항목은 결제 대기 상태이다")
    void createPendingOrder() {
        Order order = order(seat(1, 10000));

        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertEquals(OrderItemStatus.PENDING, order.getItems().getFirst().getStatus());
    }

    @Test
    @DisplayName("주문 생성 시 모든 좌석의 가격을 합산한다")
    void calculateTotalAmount() {
        Order order = order(seat(1, 10000), seat(2, 20000));

        assertEquals(30000L, order.getTotalAmount().longValue());
        assertEquals(2, order.getItems().size());
    }

    @Test
    @DisplayName("무료 좌석도 주문할 수 있다")
    void allowFreeSeat() {
        Order order = order(seat(1, 0));

        assertEquals(0L, order.getTotalAmount().longValue());
    }

    @Test
    @DisplayName("주문 항목이 없으면 주문 생성에 실패한다")
    void rejectEmptyOrder() {
        BusinessException exception = assertThrows(BusinessException.class, () -> order());

        assertEquals(OrderErrorCode.ORDER_EMPTY, exception.getErrorCode());
    }

    @Test
    @DisplayName("동일한 좌석을 중복 주문할 수 없다")
    void rejectDuplicateSeat() {
        BusinessException exception =
                assertThrows(BusinessException.class, () -> order(seat(1, 10000), seat(1, 10000)));

        assertEquals(OrderErrorCode.ORDER_ITEM_DUPLICATED, exception.getErrorCode());
    }

    @Test
    @DisplayName("좌석 가격이 음수이면 주문 생성에 실패한다")
    void rejectNegativePrice() {
        BusinessException exception =
                assertThrows(BusinessException.class, () -> order(seat(1, -1000)));

        assertEquals(OrderErrorCode.ORDER_INVALID_PRICE, exception.getErrorCode());
    }

    @Test
    @DisplayName("동일한 요청 해시는 검증에 성공한다")
    void validateSameRequestHash() {
        Order order = order(seat(1, 10000));

        assertDoesNotThrow(() -> order.validateRequestHash(REQUEST_HASH));
    }

    @Test
    @DisplayName("다른 요청 해시가 전달되면 멱등성 충돌 예외가 발생한다")
    void rejectDifferentRequestHash() {
        Order order = order(seat(1, 10000));

        BusinessException exception =
                assertThrows(
                        BusinessException.class,
                        () -> order.validateRequestHash(HashUtils.sha256("30,40")));

        assertEquals(OrderErrorCode.IDEMPOTENCY_KEY_CONFLICT, exception.getErrorCode());
    }

    @Test
    @DisplayName("주문 금액 합산 시 오버플로가 발생하면 예외를 던진다")
    void rejectAmountOverflow() {
        assertThrows(ArithmeticException.class, () -> order(seat(1, Long.MAX_VALUE), seat(2, 1)));
    }

    @Test
    @DisplayName("주문 결제 기한은 가장 빠른 좌석 선점 만료 시각으로 설정된다")
    void useEarliestHoldExpiresAt() {
        LocalDateTime now = LocalDateTime.of(2027, 1, 1, 12, 0);

        Order order =
                order(
                        seat(1, 10000, now.plusMinutes(8)),
                        seat(2, 20000, now.plusMinutes(3)),
                        seat(3, 30000, now.plusMinutes(5)));

        assertEquals(now.plusMinutes(3), order.getPaymentExpiresAt());
    }

    @Test
    @DisplayName("좌석 순서와 관계없이 주문 결제 기한은 동일하다")
    void paymentExpiresAtIsIndependentOfSeatOrder() {
        LocalDateTime now = LocalDateTime.of(2027, 1, 1, 12, 0);

        OrderItem.Snapshot first = seat(1, 10000, now.plusMinutes(3));
        OrderItem.Snapshot second = seat(2, 20000, now.plusMinutes(8));

        Order firstOrder = order(first, second);
        Order secondOrder = order(second, first);

        assertEquals(now.plusMinutes(3), firstOrder.getPaymentExpiresAt());
        assertEquals(firstOrder.getPaymentExpiresAt(), secondOrder.getPaymentExpiresAt());
    }

    // 테스트용 주문 생성
    private Order order(OrderItem.Snapshot... snapshots) {
        return new Order("ORD-1", 1L, "key-1", REQUEST_HASH, List.of(snapshots));
    }

    // 테스트용 주문 좌석 스냅샷 생성
    private OrderItem.Snapshot seat(long id, long price) {
        return seat(id, price, LocalDateTime.of(2027, 1, 1, 12, 8));
    }

    // 선점 만료 시각을 지정한 주문 좌석 스냅샷 생성
    private OrderItem.Snapshot seat(long id, long price, LocalDateTime holdExpiresAt) {
        return new OrderItem.Snapshot(
                id,
                UUID.randomUUID(),
                2L,
                3L,
                4L,
                "테스트 공연",
                "테스트 판매자",
                "테스트 공연장",
                START,
                "A열 " + id,
                "VIP",
                price,
                holdExpiresAt);
    }
}
