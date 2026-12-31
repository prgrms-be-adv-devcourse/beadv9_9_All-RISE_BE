package com.zari.order.application;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.zari.TestcontainersConfiguration;
import com.zari.common.exception.BusinessException;
import com.zari.order.application.dto.CreateOrderCommand;
import com.zari.order.application.dto.CreateOrderResult;
import com.zari.order.application.port.SeatPort;
import com.zari.order.domain.entity.Cart;
import com.zari.order.domain.entity.CartItem;
import com.zari.order.domain.entity.OrderItem;
import com.zari.order.domain.enums.OrderStatus;
import com.zari.order.domain.exception.OrderErrorCode;
import com.zari.order.domain.repository.CartRepository;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

// 실제 PostgreSQL과 회원 락 사용. 테스트 메서드에 @Transactional을 붙이지 않는다.
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OrderConcurrencyTest {

    private static final int THREAD_COUNT = 20;

    @Autowired private OrderService orderService;
    @Autowired private CartService cartService;
    @Autowired private CartRepository cartRepository;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private TransactionTemplate tx;

    @MockitoBean private OrderSnapshotFactory orderSnapshotFactory;
    @MockitoBean private SeatPort seatPort;

    private final String key = "concurrency-" + UUID.randomUUID();
    private final Long userId = ThreadLocalRandom.current().nextLong(1_000_000L, Long.MAX_VALUE);
    private final UUID firstHoldId = UUID.randomUUID();
    private final UUID secondHoldId = UUID.randomUUID();
    private Long cartId;
    private List<Long> itemIds;

    @BeforeEach
    void setUp() {
        // 다른 스레드의 트랜잭션에서도 장바구니가 보이도록 먼저 커밋한다.
        cartId =
                tx.execute(status -> {
                    Cart cart = new Cart(userId);
                    cart.addItem(100L, firstHoldId, LocalDateTime.now());
                    cart.addItem(101L, secondHoldId, LocalDateTime.now());
                    return cartRepository.save(cart).getId();
                });

        itemIds =
                jdbc.queryForList(
                        "SELECT id FROM cart_items WHERE cart_id = ? ORDER BY schedule_seat_id",
                        Long.class,
                        cartId);
        assertEquals(2, itemIds.size());

        when(orderSnapshotFactory.create(eq(userId), anyList()))
                .thenAnswer(invocation -> {
                    List<CartItem> selected = invocation.getArgument(1);
                    return selected.stream().map(this::snapshot).toList();
                });
    }

    @Test
    @DisplayName("같은 키와 내용으로 20번 동시 요청하면 한 주문만 저장한다")
    void createOrderConcurrentlyWithSameIdempotencyKey() throws Exception {
        var command = new CreateOrderCommand(userId, itemIds, key);
        var responses = runTogether(THREAD_COUNT, i -> orderService.createOrder(command));

        var first = responses.getFirst();
        assertPending(first, 100000L);
        responses.forEach(result -> assertEquals(first, result));
        assertEquals(1L, orderCount());
        assertSeats(first.orderId(), List.of(100L, 101L));
    }

    @Test
    @DisplayName("같은 키로 좌석 구성이 다르면 먼저 저장된 요청만 성공한다")
    void rejectDifferentOrdersWithSameIdempotencyKeyConcurrently() throws Exception {
        var commands =
                List.of(
                        new CreateOrderCommand(userId, List.of(itemIds.get(0)), key),
                        new CreateOrderCommand(userId, List.of(itemIds.get(1)), key));

        // invokeAll의 반환 순서는 제출 순서와 같다. 충돌 외의 오류는 테스트 실패로 전파한다.
        List<CreateOrderResult> results =
                runTogether(
                        THREAD_COUNT,
                        i -> {
                            try {
                                return orderService.createOrder(commands.get(i % 2));
                            } catch (BusinessException e) {
                                assertEquals(
                                        OrderErrorCode.IDEMPOTENCY_KEY_CONFLICT, e.getErrorCode());
                                return null;
                            }
                        });

        int winner = results.get(0) != null ? 0 : 1;
        var accepted = results.get(winner);
        assertPending(accepted, 50000L);

        for (int i = 0; i < results.size(); i++) {
            if (i % 2 == winner) {
                assertEquals(accepted, results.get(i));
            } else {
                assertNull(results.get(i));
            }
        }

        assertEquals(1L, orderCount());
        assertSeats(accepted.orderId(), List.of(100L + winner));
        assertEquals(
                commands.get(winner).generateRequestHash(),
                jdbc.queryForObject(
                        "SELECT request_hash FROM orders WHERE id = ?",
                        String.class,
                        accepted.orderId()));
    }

    @Test
    @DisplayName("키가 다르면 같은 선점으로 결제 대기 주문 두 건을 생성할 수 있다")
    void allowTwoPendingOrdersForDifferentKeys() throws Exception {
        var results =
                runTogether(
                        2,
                        i ->
                                orderService.createOrder(
                                        new CreateOrderCommand(userId, itemIds, key + "-" + i)));

        assertNotEquals(results.get(0).orderId(), results.get(1).orderId());
        assertEquals(2L, orderCount());
        for (var result : results) {
            assertPending(result, 100000L);
            assertSeats(result.orderId(), List.of(100L, 101L));
            assertEquals(
                    List.of(firstHoldId, secondHoldId),
                    jdbc.queryForList(
                            "SELECT hold_id FROM order_items WHERE order_id = ? ORDER BY schedule_seat_id",
                            UUID.class,
                            result.orderId()));
        }
    }

    @Test
    @DisplayName("주문이 먼저 락을 얻으면 삭제는 주문 커밋 후 진행되고 주문 내역은 남는다")
    void orderBeforeCartRemoval() throws Exception {
        var command = new CreateOrderCommand(userId, itemIds, key);

        runWithContention(
                () -> assertPending(orderService.createOrder(command), 100000L),
                () -> cartService.removeCartItems(userId, itemIds));

        assertCartRemoved();
        assertEquals(1L, orderCount());
        Long orderId =
                jdbc.queryForObject(
                        "SELECT id FROM orders WHERE user_id = ? AND idempotency_key = ?",
                        Long.class,
                        userId,
                        key);
        assertSeats(orderId, List.of(100L, 101L));
    }

    @Test
    @DisplayName("삭제가 먼저 락을 얻으면 주문은 삭제 커밋 후 실패하고 저장되지 않는다")
    void cartRemovalBeforeOrder() throws Exception {
        var command = new CreateOrderCommand(userId, itemIds, key);

        runWithContention(
                () -> cartService.removeCartItems(userId, itemIds),
                () -> {
                    var error =
                            assertThrows(
                                    BusinessException.class,
                                    () -> orderService.createOrder(command));
                    assertEquals(OrderErrorCode.CART_ITEM_NOT_FOUND, error.getErrorCode());
                });

        assertCartRemoved();
        assertEquals(0L, orderCount());
    }

    private <T> List<T> runTogether(int count, IntFunction<T> task) throws Exception {
        var start = new CyclicBarrier(count);
        List<Callable<T>> tasks = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int index = i;
            tasks.add(() -> {
                start.await(10, SECONDS);
                return task.apply(index);
            });
        }

        try (var pool = Executors.newFixedThreadPool(count)) {
            var futures = pool.invokeAll(tasks, 60, SECONDS);
            List<T> results = new ArrayList<>();
            for (var future : futures) {
                assertFalse(future.isCancelled(), "병렬 요청 제한 시간 초과");
                results.add(future.get());
            }
            return results;
        }
    }

    // 첫 서비스의 트랜잭션을 열어 둔 채 두 번째 서비스를 다른 DB 연결에서 실행한다.
    private void runWithContention(Runnable first, Runnable second) throws Exception {
        try (var pool = Executors.newSingleThreadExecutor()) {
            var pending =
                    tx.execute(status -> {
                        first.run();
                        var future = pool.submit(second);
                        long deadline = System.nanoTime() + SECONDS.toNanos(10);

                        while (!hasAdvisoryWaiter()) {
                            if (future.isDone()) {
                                fail("첫 트랜잭션 커밋 전에 두 번째 작업 종료. 회원 락과 트랜잭션 설정 확인");
                            }
                            if (System.nanoTime() >= deadline) {
                                fail("회원 Advisory Lock 대기 미확인. DB 연결 풀과 락 구현 확인");
                            }
                            try {
                                TimeUnit.MILLISECONDS.sleep(20);
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                                throw new IllegalStateException("락 대기 확인 중 인터럽트", e);
                            }
                        }
                        return future;
                    });
            // 첫 번째 트랜잭션 커밋으로 락이 풀린 다음에만 두 번째 작업을 기다린다.
            assertNotNull(pending);
            pending.get(20, SECONDS);
        }
    }

    private boolean hasAdvisoryWaiter() {
        return Boolean.TRUE.equals(
                jdbc.queryForObject(
                        """
                        SELECT EXISTS (
                            SELECT 1
                            FROM pg_locks waiting
                            WHERE waiting.locktype = 'advisory'
                              AND NOT waiting.granted
                              AND pg_backend_pid() = ANY(pg_blocking_pids(waiting.pid))
                        )
                        """,
                        Boolean.class));
    }

    private long orderCount() {
        return Objects.requireNonNull(
                jdbc.queryForObject(
                        """
                        SELECT COUNT(*) FROM orders
                        WHERE user_id = ? AND idempotency_key IN (?, ?, ?)
                        """,
                        Long.class,
                        userId,
                        key,
                        key + "-0",
                        key + "-1"));
    }

    private void assertSeats(Long orderId, List<Long> expected) {
        assertEquals(
                expected,
                jdbc.queryForList(
                        "SELECT schedule_seat_id FROM order_items WHERE order_id = ? ORDER BY schedule_seat_id",
                        Long.class,
                        orderId));
    }

    private void assertCartRemoved() {
        assertEquals(
                List.of(),
                jdbc.queryForList(
                        "SELECT id FROM cart_items WHERE cart_id = ?", Long.class, cartId));
        Set<SeatPort.HoldKey> expected =
                Set.of(
                        new SeatPort.HoldKey(100L, firstHoldId),
                        new SeatPort.HoldKey(101L, secondHoldId));
        verify(seatPort)
                .releaseMatching(
                        eq(userId),
                        argThat(keys ->
                                keys != null
                                        && keys.size() == 2
                                        && new HashSet<>(keys).equals(expected)));
    }

    private void assertPending(CreateOrderResult result, long amount) {
        assertNotNull(result);
        assertNotNull(result.orderId());
        assertEquals(OrderStatus.PENDING, result.status());
        assertEquals(amount, result.totalAmount().longValue());
    }

    private OrderItem.Snapshot snapshot(CartItem item) {
        return new OrderItem.Snapshot(
                item.getScheduleSeatId(),
                item.getHoldId(),
                1L,
                1L,
                1L,
                "테스트 공연",
                "테스트 판매자",
                "테스트 공연장",
                LocalDateTime.of(2027, 1, 10, 18, 0),
                "A-" + item.getScheduleSeatId(),
                "VIP",
                50000L,
                LocalDateTime.of(2027, 1, 1, 12, 8));
    }

    @AfterEach
    void cleanUp() {
        tx.executeWithoutResult(status -> {
            Object[] params = {userId, key, key + "-0", key + "-1"};
            jdbc.update(
                    """
                    DELETE FROM order_items WHERE order_id IN (
                        SELECT id FROM orders
                        WHERE user_id = ? AND idempotency_key IN (?, ?, ?)
                    )
                    """,
                    params);
            jdbc.update(
                    "DELETE FROM orders WHERE user_id = ? AND idempotency_key IN (?, ?, ?)",
                    params);
            if (cartId != null) {
                jdbc.update("DELETE FROM cart_items WHERE cart_id = ?", cartId);
                jdbc.update("DELETE FROM carts WHERE id = ? AND user_id = ?", cartId, userId);
            }
        });
    }
}
