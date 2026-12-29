package com.zari.order.application;

import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import com.zari.order.application.dto.AddCartItemCommand;
import com.zari.order.application.dto.CartResult;
import com.zari.order.application.port.MemberLockPort;
import com.zari.order.application.port.PerformancePort;
import com.zari.order.application.port.SeatPort;
import com.zari.order.application.port.SeatPort.HoldKey;
import com.zari.order.domain.entity.Cart;
import com.zari.order.domain.entity.CartItem;
import com.zari.order.domain.exception.OrderErrorCode;
import com.zari.order.domain.repository.CartRepository;
import com.zari.order.domain.repository.OrderRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CartService {

    private final CartRepository cartRepository;
    private final OrderRepository orderRepository;
    private final SeatPort seatPort;
    private final MemberLockPort memberLockPort;
    private final Clock clock;
    private final PerformancePort performancePort;

    // 좌석 중복 및 예매 수량 제한을 검증하고 좌석 선점 후 장바구니에 등록
    @Transactional(rollbackFor = Exception.class)
    public List<CartResult.Added> addCartItems(AddCartItemCommand command) {
        Long userId = validId(command.userId());
        Long scheduleId = validId(command.scheduleId());
        List<Long> scheduleSeatIds = validIds(command.scheduleSeatIds());
        // 동일 회원의 동시 요청 직렬화
        memberLockPort.lock(userId);
        Cart cart = cartRepository.findByUserId(userId).orElseGet(() -> new Cart(userId));
        // 장바구니 내 중복 좌석 검증
        boolean hasDuplicateSeat =
                cart.getItems().stream()
                        .anyMatch(
                                cartItem -> scheduleSeatIds.contains(cartItem.getScheduleSeatId()));

        if (hasDuplicateSeat) {
            throw new BusinessException(OrderErrorCode.CART_ITEM_DUPLICATED);
        }

        // 동일 회차의 유효 선점 수량 및 결제 완료 수량 조회
        int heldCount = seatPort.countHeld(userId, scheduleId);
        long purchasedCount = orderRepository.countPurchasedSeats(userId, scheduleId);

        // 동일 회차의 예매 가능 수량 검증
        if (heldCount < 0 || purchasedCount < 0) {
            throw new IllegalStateException("좌석 수 조회 결과가 음수입니다.");
        }

        // 공연별 예매 가능 수량 조회
        PerformancePort.ScheduleDetail scheduleDetail =
                performancePort.findScheduleDetails(Set.of(scheduleId)).get(scheduleId);

        if (scheduleDetail == null) {
            throw new BusinessException(CommonErrorCode.DATA_NOT_FOUND, "회차 정보가 없습니다.");
        }

        if (heldCount + purchasedCount + scheduleSeatIds.size() > scheduleDetail.bookingLimit()) {
            throw new BusinessException(OrderErrorCode.SEAT_LIMIT_EXCEEDED);
        }

        // 좌석 일괄 선점
        Map<Long, SeatPort.Held> heldSeats = seatPort.holdAll(userId, scheduleId, scheduleSeatIds);
        LocalDateTime now = LocalDateTime.now(clock);
        Set<Long> requestedSeatIds = new HashSet<>(scheduleSeatIds);

        // 요청한 좌석과 실제 선점된 좌석의 일치 여부 검증
        if (!heldSeats.keySet().equals(requestedSeatIds)) {
            List<Long> failedSeatIds =
                    scheduleSeatIds.stream()
                            .filter(scheduleSeatId -> !heldSeats.containsKey(scheduleSeatId))
                            .toList();

            throw new BusinessException(
                    OrderErrorCode.SEAT_HOLD_FAILED, "선점하지 못한 좌석입니다. " + failedSeatIds);
        }

        // 선점 정보의 유효성 검증
        for (Long scheduleSeatId : scheduleSeatIds) {
            SeatPort.Held heldSeat = heldSeats.get(scheduleSeatId);

            if (heldSeat == null
                    || !userId.equals(heldSeat.userId())
                    || !scheduleId.equals(heldSeat.scheduleId())
                    || !heldSeat.expiresAt().isAfter(heldSeat.startedAt())
                    || heldSeat.price() < 0) {
                throw new IllegalStateException("유효하지 않은 선점 결과 " + scheduleSeatId);
            }

            if (!heldSeat.expiresAt().isAfter(now)) {
                throw new BusinessException(OrderErrorCode.CART_ITEM_EXPIRED);
            }
        }
        // 선점된 좌석을 장바구니에 추가
        for (Long scheduleSeatId : scheduleSeatIds) {
            SeatPort.Held heldSeat = heldSeats.get(scheduleSeatId);
            cart.addItem(scheduleSeatId, heldSeat.holdId(), heldSeat.startedAt());
        }
        Cart savedCart = cartRepository.save(cart);
        // 공연장 좌석 이름 일괄 조회
        Set<Long> venueSeatIds =
                heldSeats.values().stream()
                        .map(SeatPort.Held::venueSeatId)
                        .collect(Collectors.toSet());

        Map<Long, String> seatLabels = performancePort.findSeatLabels(venueSeatIds);

        if (venueSeatIds.stream().anyMatch(id -> seatLabels.get(id) == null)) {
            throw new IllegalStateException("공연장 좌석 정보가 누락되었습니다.");
        }
        // 새로 등록한 장바구니 항목 반환
        return savedCart.getItems().stream()
                .filter(cartItem -> heldSeats.containsKey(cartItem.getScheduleSeatId()))
                .map(cartItem -> {
                    SeatPort.Held heldSeat = heldSeats.get(cartItem.getScheduleSeatId());
                    return new CartResult.Added(
                            cartItem.getId(),
                            cartItem.getScheduleSeatId(),
                            seatLabels.get(heldSeat.venueSeatId()),
                            heldSeat.seatGrade(),
                            heldSeat.price(),
                            heldSeat.expiresAt());
                })
                .toList();
    }

    // 회원의 장바구니를 조회하고 좌석별 선점 만료 여부와 유효 좌석의 총금액 계산
    public CartResult getCart(Long userId) {
        Cart cart = cartRepository.findByUserId(validId(userId)).orElse(null);

        if (cart == null || cart.getItems().isEmpty()) {
            Long cartId = cart == null ? null : cart.getId();
            return new CartResult(cartId, List.of(), 0);
        }
        List<HoldKey> holdKeys = keys(cart.getItems());
        Map<Long, SeatPort.Detail> seatDetails = seatPort.describe(userId, holdKeys);
        // 회차 및 공연장 좌석 ID 추출
        Set<Long> scheduleIds =
                seatDetails.values().stream()
                        .map(SeatPort.Detail::scheduleId)
                        .collect(Collectors.toSet());

        Set<Long> venueSeatIds =
                seatDetails.values().stream()
                        .map(SeatPort.Detail::venueSeatId)
                        .collect(Collectors.toSet());

        // 공연 및 좌석 이름 일괄 조회
        Map<Long, PerformancePort.ScheduleDetail> scheduleDetails =
                performancePort.findScheduleDetails(scheduleIds);

        Map<Long, String> seatLabels = performancePort.findSeatLabels(venueSeatIds);
        LocalDateTime now = LocalDateTime.now(clock);

        // 좌석별 상세 정보 및 선점 만료 여부 확인
        List<CartResult.Item> cartItems =
                cart.getItems().stream()
                        .map(cartItem -> {
                            SeatPort.Detail seatDetail =
                                    seatDetails.get(cartItem.getScheduleSeatId());

                            if (seatDetail == null) {
                                throw new IllegalStateException(
                                        "좌석 정보 누락 " + cartItem.getScheduleSeatId());
                            }
                            PerformancePort.ScheduleDetail scheduleDetail =
                                    scheduleDetails.get(seatDetail.scheduleId());

                            String seatLabel = seatLabels.get(seatDetail.venueSeatId());

                            if (scheduleDetail == null || seatLabel == null) {
                                throw new IllegalStateException("공연 또는 좌석 정보가 누락되었습니다.");
                            }
                            boolean expired =
                                    !seatDetail.active()
                                            || seatDetail.holdExpiresAt() == null
                                            || !now.isBefore(seatDetail.holdExpiresAt());
                            return new CartResult.Item(
                                    cartItem.getId(),
                                    cartItem.getScheduleSeatId(),
                                    scheduleDetail.performanceId(),
                                    scheduleDetail.performanceTitle(),
                                    seatDetail.scheduleId(),
                                    scheduleDetail.scheduleStartAt(),
                                    seatLabel,
                                    seatDetail.seatGrade(),
                                    seatDetail.price(),
                                    seatDetail.holdExpiresAt(),
                                    expired);
                        })
                        .toList();
        // 선점이 유효한 좌석의 총금액 계산
        long totalAmount =
                cartItems.stream()
                        .filter(cartItem -> !cartItem.expired())
                        .mapToLong(CartResult.Item::price)
                        .reduce(0L, Math::addExact);

        return new CartResult(cart.getId(), cartItems, totalAmount);
    }

    // 장바구니 항목의 소유권을 검증하고 해당 좌석의 선점 해제 및 항목 삭제
    @Transactional(rollbackFor = Exception.class)
    public void removeCartItems(Long userId, List<Long> cartItemIds) {
        validId(userId);
        List<Long> validatedCartItemIds = validIds(cartItemIds);
        memberLockPort.lock(userId);
        Cart cart =
                cartRepository
                        .findByUserId(userId)
                        .orElseThrow(() -> new BusinessException(OrderErrorCode.CART_NOT_FOUND));
        Set<Long> requestedCartItemIds = new HashSet<>(validatedCartItemIds);
        List<CartItem> targetCartItems =
                cart.getItems().stream()
                        .filter(cartItem -> requestedCartItemIds.contains(cartItem.getId()))
                        .toList();
        // 요청한 항목이 모두 본인의 장바구니에 존재하는지 검증
        if (targetCartItems.size() != validatedCartItemIds.size()) {
            throw new BusinessException(OrderErrorCode.CART_ITEM_NOT_FOUND);
        }

        List<HoldKey> holdKeys = keys(targetCartItems);
        seatPort.releaseMatching(userId, holdKeys);
        cart.removeItems(validatedCartItemIds);
        cartRepository.save(cart);
    }

    // 장바구니 항목을 좌석 선점 식별 정보로 변환
    private static List<HoldKey> keys(List<CartItem> items) {
        return items.stream()
                .map(cartItem -> new HoldKey(cartItem.getScheduleSeatId(), cartItem.getHoldId()))
                .toList();
    }

    // 단일 ID의 유효성 검증
    private static Long validId(Long id) {
        if (id == null || id <= 0) {
            throw new BusinessException(CommonErrorCode.INVALID_PARAMETER);
        }
        return id;
    }

    // ID 목록의 빈 값, 중복 및 개별 ID 유효성 검증
    private static List<Long> validIds(List<Long> ids) {
        if (ids == null || ids.isEmpty() || new HashSet<>(ids).size() != ids.size()) {
            throw new BusinessException(CommonErrorCode.INVALID_PARAMETER);
        }
        for (Long id : ids) {
            validId(id);
        }
        return List.copyOf(ids);
    }
}
