package com.zari.order.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.zari.TestcontainersConfiguration;
import com.zari.order.domain.entity.Cart;
import com.zari.order.domain.entity.Order;
import com.zari.order.domain.entity.OrderItem;
import com.zari.order.domain.repository.CartRepository;
import com.zari.order.domain.repository.OrderRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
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

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private Order order(String number, Long userId, Long seatId) {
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
                        new BigDecimal("0.1000"));
        return new Order(number, userId, "key-" + number, List.of(seat));
    }
}
