package com.zari.order.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.zari.TestcontainersConfiguration;
import com.zari.common.crypto.HashUtils;
import com.zari.order.application.dto.CreateOrderResult;
import com.zari.order.domain.entity.Cart;
import com.zari.order.domain.entity.Order;
import com.zari.order.domain.entity.OrderItem;
import com.zari.order.domain.repository.CartRepository;
import com.zari.order.domain.repository.OrderRepository;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class OrderRepositoryIntegrationTest {

    @Autowired private CartRepository carts;
    @Autowired private OrderRepository orders;
    @Autowired private EntityManager entityManager;

    @Test
    void savesCartWithSeatsAndLoadsThemTogether() {
        Cart cart = new Cart(101L);
        cart.addItem(10L, UUID.randomUUID(), LocalDateTime.of(2026, 12, 25, 12, 0));
        carts.save(cart);
        flushAndClear();

        Cart found = carts.findByUserId(101L).orElseThrow();
        entityManager.clear();
        assertEquals(10L, found.getItems().getFirst().getScheduleSeatId().longValue());
        assertTrue(carts.findByUserId(102L).isEmpty());
    }

    @Test
    void loadsOrderWithSnapshotOnlyForItsOwner() {
        Order saved = orders.save(order("A", 101L, 10L));
        flushAndClear();

        Order found = orders.findByIdAndUserId(saved.getId(), 101L).orElseThrow();
        entityManager.clear();
        assertEquals(saved.getId(), found.getId());
        assertEquals("공연 A", found.getItems().getFirst().getPerformanceTitle());
        assertTrue(orders.findByIdAndUserId(saved.getId(), 102L).isEmpty());
    }

    @Test
    void scopesIdempotencyLookupToOwner() {
        Order saved = orders.save(order("B", 101L, 11L));
        flushAndClear();

        Order found = orders.findByIdempotencyKeyAndUserId("key-B", 101L).orElseThrow();
        assertEquals(saved.getId(), found.getId());
        assertTrue(orders.findByIdempotencyKeyAndUserId("key-B", 102L).isEmpty());
    }

    @Test
    void pagesOnlyTheMembersOrdersNewestFirst() {
        orders.save(order("C", 101L, 12L));
        orders.save(order("D", 101L, 13L));
        orders.save(order("E", 102L, 14L));
        flushAndClear();

        assertEquals("D", orders.findHistoryByUserId(101L, 0, 1).getFirst().getOrderNumber());
        assertEquals("C", orders.findHistoryByUserId(101L, 1, 1).getFirst().getOrderNumber());
        assertTrue(orders.findHistoryByUserId(101L, 2, 1).isEmpty());
    }

    @Test
    @DisplayName("서로 다른 회원은 동일한 멱등성 키로 주문을 생성할 수 있다")
    void allowsSameIdempotencyKeyForDifferentUsers() {
        String key = UUID.randomUUID().toString();

        Order first = orders.save(order("F", 101L, 15L, key));
        Order second = orders.save(order("G", 102L, 16L, key));

        flushAndClear();

        Order firstFound = orders.findByIdempotencyKeyAndUserId(key, 101L).orElseThrow();

        Order secondFound = orders.findByIdempotencyKeyAndUserId(key, 102L).orElseThrow();

        assertEquals(first.getId(), firstFound.getId());
        assertEquals(second.getId(), secondFound.getId());
    }

    @Test
    @DisplayName("동일 회원은 동일한 멱등성 키로 주문을 중복 저장할 수 없다")
    void rejectsDuplicateIdempotencyKeyForSameUser() {
        String key = UUID.randomUUID().toString();

        orders.save(order("H", 101L, 17L, key));
        flushAndClear();

        assertThrows(
                DataIntegrityViolationException.class,
                () -> {
                    orders.save(order("I", 101L, 18L, key));
                    entityManager.flush();
                });
    }

    @Test
    @DisplayName("주문 생성 응답에 결제 기한과 주문 좌석 정보가 포함된다")
    void returnsPaymentExpiresAtAndOrderItems() {
        Order saved = orders.save(order("I", 101L, 17L));

        CreateOrderResult result = CreateOrderResult.from(saved);

        assertEquals(saved.getId(), result.orderId());
        assertEquals("I", result.orderNumber());
        assertEquals(10000L, result.totalAmount());
        assertEquals(LocalDateTime.of(2027, 1, 1, 12, 8), result.holdExpiresAt());

        assertEquals(1, result.items().size());

        CreateOrderResult.Item item = result.items().getFirst();

        assertNotNull(item.orderItemId());
        assertEquals(17L, item.scheduleSeatId());
        assertEquals("공연 I", item.performanceTitle());
        assertEquals(LocalDateTime.of(2027, 1, 1, 18, 0), item.scheduleStartAt());
        assertEquals("공연장", item.venueName());
        assertEquals("A열 17", item.seatLabel());
        assertEquals("VIP", item.seatGrade());
        assertEquals(10000L, item.price());
    }

    @Test
    @DisplayName("주문 저장 후 재조회해도 결제 기한과 주문 좌석 정보가 유지된다")
    void preservesPaymentExpiresAtAndOrderItems() {
        Order saved = orders.save(order("J", 101L, 18L));

        CreateOrderResult original = CreateOrderResult.from(saved);

        flushAndClear();

        Order found = orders.findByIdempotencyKeyAndUserId("key-J", 101L).orElseThrow();

        CreateOrderResult reloaded = CreateOrderResult.from(found);

        assertEquals(original, reloaded);
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    // 기본 멱등성 키를 사용하는 테스트용 주문 생성
    private Order order(String number, Long userId, Long seatId) {
        return order(number, userId, seatId, "key-" + number);
    }

    // 멱등성 키를 직접 지정할 수 있는 테스트용 주문 생성
    private Order order(String number, Long userId, Long seatId, String idempotencyKey) {
        OrderItem.Snapshot seat =
                new OrderItem.Snapshot(
                        seatId,
                        UUID.randomUUID(),
                        2L,
                        3L,
                        4L,
                        "공연 " + number,
                        "판매자",
                        "공연장",
                        LocalDateTime.of(2027, 1, 1, 18, 0),
                        "A열 " + seatId,
                        "VIP",
                        10000L,
                        LocalDateTime.of(2027, 1, 1, 12, 8));
        return new Order(
                number,
                userId,
                idempotencyKey,
                HashUtils.sha256(String.valueOf(seatId)),
                List.of(seat));
    }
}
