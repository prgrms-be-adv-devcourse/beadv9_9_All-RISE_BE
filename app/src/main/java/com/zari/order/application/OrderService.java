package com.zari.order.application;

import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import com.zari.order.application.dto.CreateOrderCommand;
import com.zari.order.application.dto.CreateOrderResult;
import com.zari.order.application.port.MemberLockPort;
import com.zari.order.domain.entity.Cart;
import com.zari.order.domain.entity.CartItem;
import com.zari.order.domain.entity.Order;
import com.zari.order.domain.entity.OrderItem;
import com.zari.order.domain.exception.OrderErrorCode;
import com.zari.order.domain.repository.CartRepository;
import com.zari.order.domain.repository.OrderRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final MemberLockPort memberLockPort;
    private final OrderSnapshotFactory orderSnapshotFactory;

    // 장바구니에서 선택한 항목으로 주문 생성
    @Transactional(rollbackFor = Exception.class)
    public CreateOrderResult createOrder(CreateOrderCommand command) {
        if (command == null) {
            throw new BusinessException(CommonErrorCode.INVALID_PARAMETER);
        }

        Long userId = command.userId();
        String requestHash = command.generateRequestHash();

        // 동일 회원의 동시 요청 직렬화
        memberLockPort.lock(userId);

        // 멱등성 검증 및 기존 주문 반환
        Optional<Order> existingOrder = findExistingOrder(command, requestHash);

        if (existingOrder.isPresent()) {
            return CreateOrderResult.from(existingOrder.get());
        }

        // 주문 대상 장바구니 항목 조회
        List<CartItem> selectedItems = getSelectedCartItems(userId, command.cartItemIds());

        // 좌석 선점 검증 및 주문 스냅샷 생성
        List<OrderItem.Snapshot> snapshots = orderSnapshotFactory.create(userId, selectedItems);

        // 주문 생성 및 금액 확정
        Order order =
                new Order(
                        generateOrderNumber(),
                        userId,
                        command.idempotencyKey(),
                        requestHash,
                        snapshots);

        return CreateOrderResult.from(orderRepository.save(order));
    }

    // 회원의 장바구니에서 주문 대상 항목 조회
    private List<CartItem> getSelectedCartItems(Long userId, List<Long> cartItemIds) {

        Cart cart =
                cartRepository
                        .findByUserId(userId)
                        .orElseThrow(() -> new BusinessException(OrderErrorCode.CART_NOT_FOUND));

        return cart.selectItems(cartItemIds);
    }

    // 고유 주문 번호 생성
    private String generateOrderNumber() {
        return "ORD-" + UUID.randomUUID();
    }

    // 동일 멱등성 키의 기존 주문 조회 및 요청 내용 검증
    private Optional<Order> findExistingOrder(CreateOrderCommand command, String requestHash) {

        Optional<Order> existingOrder =
                orderRepository.findByIdempotencyKeyAndUserId(
                        command.idempotencyKey(), command.userId());

        existingOrder.ifPresent(order -> order.validateRequestHash(requestHash));

        return existingOrder;
    }
}
