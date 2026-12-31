package com.zari.order.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import com.zari.common.exception.ErrorCode;
import com.zari.order.application.dto.AddCartItemCommand;
import com.zari.order.application.dto.CartResult;
import com.zari.order.application.port.MemberLockPort;
import com.zari.order.application.port.PerformancePort;
import com.zari.order.application.port.SeatPort;
import com.zari.order.domain.entity.Cart;
import com.zari.order.domain.entity.CartItem;
import com.zari.order.domain.exception.OrderErrorCode;
import com.zari.order.domain.repository.CartRepository;
import com.zari.order.domain.repository.OrderRepository;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CartServiceTest implements SeatPort, CartRepository, MemberLockPort, PerformancePort {

    private final Clock clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC);
    private LocalDateTime bookingStartAt = LocalDateTime.now(clock).minusDays(1);
    private LocalDateTime bookingEndAt = LocalDateTime.now(clock).plusDays(1);
    private final LocalDateTime now = LocalDateTime.now(clock);
    private final OrderRepository orderRepository = mock(OrderRepository.class);
    private final CartService service =
            new CartService(this, orderRepository, this, this, clock, this);
    private final Map<Long, UUID> holdIds = new HashMap<>();

    private Cart cart;
    private int heldCount;
    private int bookingLimit = 4;
    private int saves;
    private boolean partial;
    private boolean failRelease;
    private List<HoldKey> released = List.of();

    @Test
    @DisplayName("동일 회차 최대 4석까지 등록하고 신규 좌석만 반환한다")
    void addAtLimitAndReturnOnlyNewSeats() {
        heldCount = 2;

        List<CartResult.Added> added = service.addCartItems(command(10L, 11L));

        check(added.size() == 2 && added.getFirst().cartItemId() == 110L);
        check(added.getFirst().holdExpiresAt().equals(now.plusMinutes(8)));
        check(cart.getItems().getFirst().getHoldStartedAt().equals(now));
        check(cart.getItems().getFirst().getHoldId().equals(holdIds.get(10L)));
    }

    @Test
    @DisplayName("빈 요청과 중복 좌석 등록을 거부한다")
    void rejectDuplicatesAndEmptyInput() {
        reject(CommonErrorCode.INVALID_PARAMETER, () -> service.addCartItems(command()));
        reject(CommonErrorCode.INVALID_PARAMETER, () -> service.addCartItems(command(10L, 10L)));

        service.addCartItems(command(10L));

        reject(OrderErrorCode.CART_ITEM_DUPLICATED, () -> service.addCartItems(command(10L)));
        check(saves == 1);
    }

    @Test
    @DisplayName("동일 회차 최대 예매 수량을 초과하면 등록을 거부한다")
    void rejectOverLimit() {
        heldCount = 3;

        reject(OrderErrorCode.SEAT_LIMIT_EXCEEDED, () -> service.addCartItems(command(10L, 11L)));

        check(saves == 0);
    }

    @Test
    @DisplayName("선점 수량과 구매 완료 수량을 합산하여 최대 4석까지 등록할 수 있다")
    void addAtLimitWithPurchasedSeats() {
        heldCount = 1;
        when(orderRepository.countPurchasedSeats(1L, 7L)).thenReturn(2L);

        List<CartResult.Added> added = service.addCartItems(command(10L));

        check(added.size() == 1);
        check(saves == 1);
    }

    @Test
    @DisplayName("선점 수량과 구매 완료 수량의 합이 예매 제한을 초과하면 등록을 거부한다")
    void rejectOverLimitWithPurchasedSeats() {
        heldCount = 2;
        when(orderRepository.countPurchasedSeats(1L, 7L)).thenReturn(2L);

        reject(OrderErrorCode.SEAT_LIMIT_EXCEEDED, () -> service.addCartItems(command(10L)));

        check(saves == 0);
        check(holdIds.isEmpty());
    }

    @Test
    @DisplayName("이미 최대 수량을 구매한 경우 추가 등록을 거부한다")
    void rejectWhenAlreadyPurchasedAtLimit() {
        when(orderRepository.countPurchasedSeats(1L, 7L)).thenReturn(4L);

        reject(OrderErrorCode.SEAT_LIMIT_EXCEEDED, () -> service.addCartItems(command(10L)));

        check(saves == 0);
        check(holdIds.isEmpty());
    }

    @Test
    @DisplayName("이미 3석을 구매한 경우 1석을 추가 등록할 수 있다")
    void addOneSeatAfterPurchasingThree() {
        when(orderRepository.countPurchasedSeats(1L, 7L)).thenReturn(3L);

        List<CartResult.Added> added = service.addCartItems(command(10L));

        check(added.size() == 1);
        check(saves == 1);
    }

    @Test
    @DisplayName("선점 및 구매 완료 좌석이 없으면 4석을 일괄 등록할 수 있다")
    void addFourSeatsWithoutExistingSeats() {
        List<CartResult.Added> added = service.addCartItems(command(10L, 11L, 12L, 13L));

        check(added.size() == 4);
        check(saves == 1);
    }

    @Test
    @DisplayName("일부 좌석만 선점된 경우 장바구니에 저장하지 않는다")
    void rejectPartialHold() {
        partial = true;

        reject(OrderErrorCode.SEAT_HOLD_FAILED, () -> service.addCartItems(command(10L, 11L)));

        check(saves == 0);
    }

    @Test
    @DisplayName("빈 장바구니를 조회하고 다른 회원의 장바구니 접근을 제한한다")
    void emptyAndOtherMember() {
        check(service.getCart(1L).items().isEmpty());

        service.addCartItems(command(10L));

        check(service.getCart(2L).items().isEmpty());

        reject(OrderErrorCode.CART_NOT_FOUND, () -> service.removeCartItems(2L, List.of(110L)));

        check(released.isEmpty());
    }

    @Test
    @DisplayName("여러 공연을 조회하고 만료된 좌석은 총금액에서 제외한다")
    void multipleShowsAndExpiryBoundary() {
        service.addCartItems(command(10L));
        service.addCartItems(new AddCartItemCommand(1L, 8L, List.of(11L)));

        CartResult result = service.getCart(1L);

        check(result.items().size() == 2 && result.totalAmount() == 5000);
        check(result.items().getLast().expired());
        check(result.items().getLast().scheduleId() == 8L);
    }

    @Test
    @DisplayName("일괄 삭제 전 모든 항목을 검증하고 선택한 좌석만 선점 해제한다")
    void validateAllBeforeBatchDelete() {
        service.addCartItems(command(10L, 12L, 13L));

        reject(
                OrderErrorCode.CART_ITEM_NOT_FOUND,
                () -> service.removeCartItems(1L, List.of(110L, 999L)));

        check(released.isEmpty() && cart.getItems().size() == 3);

        service.removeCartItems(1L, List.of(110L, 112L));

        check(
                released.equals(
                        List.of(
                                new HoldKey(10L, holdIds.get(10L)),
                                new HoldKey(12L, holdIds.get(12L)))));

        check(cart.getItems().getFirst().getScheduleSeatId() == 13L);
    }

    @Test
    @DisplayName("좌석 선점 해제에 실패하면 장바구니 항목을 삭제하지 않는다")
    void releaseErrorStopsDelete() {
        service.addCartItems(command(10L));
        failRelease = true;

        assertThrows(IllegalStateException.class, () -> service.removeCartItems(1L, List.of(110L)));

        check(cart.getItems().size() == 1 && saves == 1);
    }

    @Test
    @DisplayName("예매 시작 전에는 장바구니에 좌석을 담을 수 없다")
    void rejectBeforeBookingStart() {
        bookingStartAt = LocalDateTime.now(clock).plusMinutes(1);

        reject(OrderErrorCode.BOOKING_NOT_STARTED, () -> service.addCartItems(command(10L)));

        assertEquals(0, saves);
    }

    @Test
    @DisplayName("예매 종료 시각과 현재 시각이 같으면 장바구니 등록에 실패한다")
    void rejectAtBookingEnd() {
        bookingEndAt = LocalDateTime.now(clock);

        reject(OrderErrorCode.BOOKING_CLOSED, () -> service.addCartItems(command(10L)));

        assertEquals(0, saves);
    }

    @Test
    @DisplayName("예매가 종료된 회차는 장바구니에 좌석을 담을 수 없다")
    void rejectAfterBookingEnd() {
        bookingEndAt = LocalDateTime.now(clock).minusMinutes(1);

        reject(OrderErrorCode.BOOKING_CLOSED, () -> service.addCartItems(command(10L)));

        assertEquals(0, saves);
    }

    // 장바구니 등록 테스트 요청 생성
    private AddCartItemCommand command(Long... ids) {
        return new AddCartItemCommand(1L, 7L, List.of(ids));
    }

    // 테스트 조건 검증
    private static void check(boolean value) {
        if (!value) {
            throw new AssertionError();
        }
    }

    // 비즈니스 예외 발생 여부 및 에러 코드 검증
    private static void reject(ErrorCode errorCode, Runnable action) {
        BusinessException exception = assertThrows(BusinessException.class, action::run);
        assertEquals(errorCode, exception.getErrorCode());
    }

    // 테스트용 장바구니 조회
    @Override
    public Optional<Cart> findByUserId(Long user) {
        return Optional.ofNullable(cart).filter(cart -> user.equals(cart.getUserId()));
    }

    // 테스트용 장바구니 저장 및 가상 PK 할당
    @Override
    public Cart save(Cart value) {
        saves++;
        cart = value;

        for (CartItem item : cart.getItems()) {
            try {
                Field id = CartItem.class.getDeclaredField("id");
                id.setAccessible(true);
                id.set(item, item.getScheduleSeatId() + 100);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        }

        return cart;
    }

    // 단위 테스트에서는 실제 회원 잠금 생략
    @Override
    public void lock(Long userId) {}

    // 테스트용 유효 선점 좌석 수 반환
    @Override
    public int countHeld(Long user, Long schedule) {
        return heldCount;
    }

    // 테스트용 좌석 선점 및 선점 식별자 발급
    @Override
    public Map<Long, Held> holdAll(Long user, Long schedule, List<Long> ids) {
        Map<Long, Held> result = new HashMap<>();

        for (Long id : ids) {
            UUID holdId = UUID.randomUUID();
            holdIds.put(id, holdId);

            result.put(
                    id, new Held(holdId, schedule, user, id, now, now.plusMinutes(8), "VIP", 5000));

            if (partial) {
                break;
            }
        }

        return result;
    }

    // 테스트용 공연 및 좌석 상세 정보 반환
    // 테스트용 좌석 상세 정보 및 선점 상태 반환
    @Override
    public Map<Long, Detail> describe(Long user, List<HoldKey> holds) {
        return Map.of(
                10L, new Detail(7L, 10L, "VIP", 5000, now.plusMinutes(8), true, null),
                11L, new Detail(8L, 11L, "S", 8000, null, false, "EXPIRED"));
    }

    // 테스트용 좌석 선점 해제 및 실패 상황 재현
    @Override
    public void releaseMatching(Long user, List<HoldKey> keys) {
        if (failRelease) {
            throw new IllegalStateException("해제 오류");
        }

        released = keys;
    }

    // 테스트용 공연 및 회차 정보 조회
    @Override
    public Map<Long, ScheduleDetail> findScheduleDetails(Set<Long> scheduleIds) {
        Map<Long, ScheduleDetail> result = new HashMap<>();

        for (Long scheduleId : scheduleIds) {
            result.put(
                    scheduleId,
                    new ScheduleDetail(
                            scheduleId == 7L ? 1L : 2L,
                            scheduleId == 7L ? "공연 A" : "공연 B",
                            scheduleId,
                            now.plusDays(2),
                            bookingLimit,
                            1L, // sellerId
                            "테스트 공연장",
                            bookingStartAt,
                            bookingEndAt));
        }

        return result;
    }

    // 테스트용 공연장 좌석 이름 조회
    @Override
    public Map<Long, String> findSeatLabels(Set<Long> venueSeatIds) {
        Map<Long, String> result = new HashMap<>();

        for (Long venueSeatId : venueSeatIds) {
            result.put(venueSeatId, "A-" + venueSeatId);
        }

        return result;
    }

    @Test
    @DisplayName("판매자가 최대 8석으로 설정한 경우 8석까지 등록할 수 있다")
    void allowEightSeatsWhenBookingLimitIsEight() {
        bookingLimit = 8;

        List<CartResult.Added> added =
                service.addCartItems(command(10L, 11L, 12L, 13L, 14L, 15L, 16L, 17L));

        check(added.size() == 8);
        check(saves == 1);
    }

    @Test
    @DisplayName("판매자가 최대 2석으로 설정한 경우 3석 등록을 거부한다")
    void rejectWhenExceedingCustomBookingLimit() {
        bookingLimit = 2;

        reject(
                OrderErrorCode.SEAT_LIMIT_EXCEEDED,
                () -> service.addCartItems(command(10L, 11L, 12L)));

        check(saves == 0);
        check(holdIds.isEmpty());
    }
}
