package com.zari.order.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.zari.common.exception.BusinessException;
import com.zari.order.application.dto.CreateOrderCommand;
import com.zari.order.application.dto.CreateOrderResult;
import com.zari.order.application.port.MemberLockPort;
import com.zari.order.domain.entity.Cart;
import com.zari.order.domain.entity.CartItem;
import com.zari.order.domain.entity.Order;
import com.zari.order.domain.entity.OrderItem;
import com.zari.order.domain.enums.OrderStatus;
import com.zari.order.domain.exception.OrderErrorCode;
import com.zari.order.domain.repository.CartRepository;
import com.zari.order.domain.repository.OrderRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock private OrderRepository orderRepository;

    @Mock private CartRepository cartRepository;

    @Mock private MemberLockPort memberLockPort;

    @Mock private OrderSnapshotFactory orderSnapshotFactory;

    @InjectMocks private OrderService orderService;

    @Test
    @DisplayName("장바구니가 존재하지 않으면 주문 생성에 실패한다")
    void rejectMissingCart() {
        // given
        CreateOrderCommand command = new CreateOrderCommand(1L, List.of(10L), "key-1");

        when(orderRepository.findByIdempotencyKeyAndUserId("key-1", 1L))
                .thenReturn(Optional.empty());

        when(cartRepository.findByUserId(1L)).thenReturn(Optional.empty());

        // when
        BusinessException exception =
                assertThrows(BusinessException.class, () -> orderService.createOrder(command));

        // then
        assertEquals(OrderErrorCode.CART_NOT_FOUND, exception.getErrorCode());

        verify(memberLockPort).lock(1L);
        verify(orderRepository, never()).save(any());
        verifyNoInteractions(orderSnapshotFactory);
    }

    // 테스트용 주문 생성 요청
    private CreateOrderCommand command(String key, Long... cartItemIds) {
        return new CreateOrderCommand(1L, List.of(cartItemIds), key);
    }

    // 테스트용 장바구니 생성
    private Cart createCart() {
        Cart cart = new Cart(1L);

        CartItem item = cart.addItem(100L, UUID.randomUUID(), LocalDateTime.of(2027, 1, 1, 12, 0));

        ReflectionTestUtils.setField(item, "id", 10L);

        return cart;
    }

    // 테스트용 주문 스냅샷 생성
    private OrderItem.Snapshot createSnapshot(CartItem item) {
        return new OrderItem.Snapshot(
                item.getScheduleSeatId(),
                item.getHoldId(),
                2L,
                3L,
                4L,
                "테스트 공연",
                "테스트 판매자",
                "테스트 공연장",
                LocalDateTime.of(2027, 1, 10, 18, 0),
                "A열 1",
                "VIP",
                50000L,
                LocalDateTime.of(2027, 1, 1, 12, 8));
    }

    // 테스트용 기존 주문 생성
    private Order createExistingOrder(CreateOrderCommand command) {
        Cart cart = createCart();

        Order order =
                new Order(
                        "ORD-TEST-001",
                        command.userId(),
                        command.idempotencyKey(),
                        command.generateRequestHash(),
                        List.of(createSnapshot(cart.getItems().getFirst())));

        ReflectionTestUtils.setField(order, "id", 1000L);

        return order;
    }

    @Test
    @DisplayName("유효한 장바구니 항목으로 주문을 생성하고 금액을 확정한다")
    void createOrderSuccessfully() {
        // given
        CreateOrderCommand command = command("key-1", 10L);
        Cart cart = createCart();
        CartItem item = cart.getItems().getFirst();

        when(orderRepository.findByIdempotencyKeyAndUserId("key-1", 1L))
                .thenReturn(Optional.empty());

        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));

        when(orderSnapshotFactory.create(1L, List.of(item)))
                .thenReturn(List.of(createSnapshot(item)));

        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> {
                    Order order = invocation.getArgument(0);
                    ReflectionTestUtils.setField(order, "id", 1000L);
                    return order;
                });

        // when
        CreateOrderResult result = orderService.createOrder(command);

        // then
        assertEquals(1000L, result.orderId());
        assertEquals(50000L, result.totalAmount());
        assertEquals(OrderStatus.PENDING, result.status());
        assertNotNull(result.orderNumber());

        ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);

        verify(orderRepository).save(captor.capture());

        Order savedOrder = captor.getValue();

        assertEquals(1L, savedOrder.getUserId());
        assertEquals("key-1", savedOrder.getIdempotencyKey());
        assertEquals(command.generateRequestHash(), savedOrder.getRequestHash());
        assertEquals(1, savedOrder.getItems().size());
    }

    @Test
    @DisplayName("동일한 멱등성 키와 동일한 요청이면 기존 주문을 반환한다")
    void returnExistingOrderForSameRequest() {
        // given
        CreateOrderCommand command = command("key-1", 10L);
        Order existingOrder = createExistingOrder(command);

        when(orderRepository.findByIdempotencyKeyAndUserId("key-1", 1L))
                .thenReturn(Optional.of(existingOrder));

        // when
        CreateOrderResult result = orderService.createOrder(command);

        // then
        assertEquals(existingOrder.getId(), result.orderId());
        assertEquals(existingOrder.getOrderNumber(), result.orderNumber());
        assertEquals(existingOrder.getTotalAmount(), result.totalAmount());

        verify(orderRepository, never()).save(any(Order.class));
        verifyNoInteractions(cartRepository, orderSnapshotFactory);
    }

    @Test
    @DisplayName("동일한 멱등성 키로 다른 주문을 요청하면 실패한다")
    void rejectDifferentRequestWithSameKey() {
        // given
        CreateOrderCommand originalCommand = command("key-1", 10L);
        CreateOrderCommand differentCommand = command("key-1", 20L);

        Order existingOrder = createExistingOrder(originalCommand);

        when(orderRepository.findByIdempotencyKeyAndUserId("key-1", 1L))
                .thenReturn(Optional.of(existingOrder));

        // when
        BusinessException exception =
                assertThrows(
                        BusinessException.class, () -> orderService.createOrder(differentCommand));

        // then
        assertEquals(OrderErrorCode.IDEMPOTENCY_KEY_CONFLICT, exception.getErrorCode());

        verify(orderRepository, never()).save(any(Order.class));
        verifyNoInteractions(cartRepository, orderSnapshotFactory);
    }

    @Test
    @DisplayName("서로 다른 멱등성 키로 동일 좌석의 결제 대기 주문을 생성할 수 있다")
    void allowPendingOrdersForSameSeatWithDifferentKeys() {
        // given
        CreateOrderCommand firstCommand = command("key-1", 10L);
        CreateOrderCommand secondCommand = command("key-2", 10L);

        Cart cart = createCart();
        CartItem item = cart.getItems().getFirst();

        when(orderRepository.findByIdempotencyKeyAndUserId("key-1", 1L))
                .thenReturn(Optional.empty());

        when(orderRepository.findByIdempotencyKeyAndUserId("key-2", 1L))
                .thenReturn(Optional.empty());

        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));

        when(orderSnapshotFactory.create(1L, List.of(item)))
                .thenReturn(List.of(createSnapshot(item)));

        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // when
        CreateOrderResult firstResult = orderService.createOrder(firstCommand);
        CreateOrderResult secondResult = orderService.createOrder(secondCommand);

        // then
        assertNotEquals(firstResult.orderNumber(), secondResult.orderNumber());

        assertEquals(OrderStatus.PENDING, firstResult.status());
        assertEquals(OrderStatus.PENDING, secondResult.status());

        ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);

        verify(orderRepository, times(2)).save(captor.capture());

        List<Order> savedOrders = captor.getAllValues();

        assertEquals("key-1", savedOrders.get(0).getIdempotencyKey());
        assertEquals("key-2", savedOrders.get(1).getIdempotencyKey());

        assertEquals(
                savedOrders.get(0).getItems().getFirst().getHoldId(),
                savedOrders.get(1).getItems().getFirst().getHoldId());
    }

    @Test
    @DisplayName("본인 장바구니에 존재하지 않는 항목이 포함되면 주문 전체가 실패한다")
    void rejectMissingCartItem() {
        // given
        CreateOrderCommand command = command("key-1", 10L, 20L);
        Cart cart = createCart();

        when(orderRepository.findByIdempotencyKeyAndUserId("key-1", 1L))
                .thenReturn(Optional.empty());

        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));

        // when
        BusinessException exception =
                assertThrows(BusinessException.class, () -> orderService.createOrder(command));

        // then
        assertEquals(OrderErrorCode.CART_ITEM_NOT_FOUND, exception.getErrorCode());

        verify(orderRepository, never()).save(any(Order.class));
        verifyNoInteractions(orderSnapshotFactory);
    }

    @Test
    @DisplayName("좌석 선점 검증에 실패하면 주문을 저장하지 않는다")
    void rejectOrderWhenSeatHoldIsInvalid() {
        // given
        CreateOrderCommand command = command("key-1", 10L);
        Cart cart = createCart();

        when(orderRepository.findByIdempotencyKeyAndUserId("key-1", 1L))
                .thenReturn(Optional.empty());

        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));

        when(orderSnapshotFactory.create(1L, cart.getItems()))
                .thenThrow(new BusinessException(OrderErrorCode.ORDER_INVALID_HOLD));

        // when
        BusinessException exception =
                assertThrows(BusinessException.class, () -> orderService.createOrder(command));

        // then
        assertEquals(OrderErrorCode.ORDER_INVALID_HOLD, exception.getErrorCode());

        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    @DisplayName("회원별 락을 획득한 후 기존 주문을 조회한다")
    void acquireMemberLockBeforeOrderLookup() {
        // given
        CreateOrderCommand command = command("key-1", 10L);
        Order existingOrder = createExistingOrder(command);

        when(orderRepository.findByIdempotencyKeyAndUserId("key-1", 1L))
                .thenReturn(Optional.of(existingOrder));

        // when
        orderService.createOrder(command);

        // then
        InOrder inOrder = inOrder(memberLockPort, orderRepository);

        inOrder.verify(memberLockPort).lock(1L);
        inOrder.verify(orderRepository).findByIdempotencyKeyAndUserId("key-1", 1L);
    }

    @Test
    @DisplayName("주문 생성 이후에도 장바구니 항목과 선점 정보가 유지된다")
    void maintainCartItemsAfterOrderCreation() {
        // given
        CreateOrderCommand command = command("key-1", 10L);
        Cart cart = createCart();
        CartItem item = cart.getItems().getFirst();

        UUID originalHoldId = item.getHoldId();
        LocalDateTime originalHoldStartedAt = item.getHoldStartedAt();

        when(orderRepository.findByIdempotencyKeyAndUserId("key-1", 1L))
                .thenReturn(Optional.empty());

        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));

        when(orderSnapshotFactory.create(1L, List.of(item)))
                .thenReturn(List.of(createSnapshot(item)));

        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // when
        orderService.createOrder(command);

        // then
        assertEquals(1, cart.getItems().size());
        assertEquals(originalHoldId, cart.getItems().getFirst().getHoldId());
        assertEquals(originalHoldStartedAt, cart.getItems().getFirst().getHoldStartedAt());

        verify(cartRepository, never()).save(any(Cart.class));
    }
}
