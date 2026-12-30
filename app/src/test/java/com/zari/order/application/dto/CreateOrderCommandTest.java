package com.zari.order.application.dto;

import static org.junit.jupiter.api.Assertions.*;

import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import com.zari.order.domain.exception.OrderErrorCode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class CreateOrderCommandTest {

    private static final Long USER_ID = 1L;
    private static final String KEY = "key-1";
    private static final List<Long> CART_ITEM_IDS = List.of(10L, 20L);

    @Test
    @DisplayName("유효한 요청으로 주문 생성 Command를 생성한다")
    void createCommandSuccessfully() {
        CreateOrderCommand command = new CreateOrderCommand(USER_ID, CART_ITEM_IDS, KEY);

        assertAll(
                () -> assertEquals(USER_ID, command.userId()),
                () -> assertEquals(CART_ITEM_IDS, command.cartItemIds()),
                () -> assertEquals(KEY, command.idempotencyKey()));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0, -1})
    @DisplayName("회원 ID가 유효하지 않으면 요청에 실패한다")
    void rejectInvalidUserId(Long userId) {
        BusinessException exception =
                assertThrows(
                        BusinessException.class,
                        () -> new CreateOrderCommand(userId, CART_ITEM_IDS, KEY));

        assertEquals(CommonErrorCode.INVALID_PARAMETER, exception.getErrorCode());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @DisplayName("주문할 장바구니 항목이 없으면 요청에 실패한다")
    void rejectEmptyCartItems(List<Long> cartItemIds) {
        BusinessException exception =
                assertThrows(
                        BusinessException.class,
                        () -> new CreateOrderCommand(USER_ID, cartItemIds, KEY));

        assertEquals(OrderErrorCode.ORDER_EMPTY, exception.getErrorCode());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0, -1})
    @DisplayName("유효하지 않은 장바구니 항목 ID가 포함되면 요청에 실패한다")
    void rejectInvalidCartItemId(Long cartItemId) {
        List<Long> cartItemIds = Arrays.asList(10L, cartItemId);

        BusinessException exception =
                assertThrows(
                        BusinessException.class,
                        () -> new CreateOrderCommand(USER_ID, cartItemIds, KEY));

        assertEquals(CommonErrorCode.INVALID_PARAMETER, exception.getErrorCode());
    }

    @Test
    @DisplayName("중복된 장바구니 항목으로 주문할 수 없다")
    void rejectDuplicateCartItems() {
        BusinessException exception =
                assertThrows(
                        BusinessException.class,
                        () -> new CreateOrderCommand(USER_ID, List.of(10L, 10L), KEY));

        assertEquals(OrderErrorCode.ORDER_ITEM_DUPLICATED, exception.getErrorCode());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    @DisplayName("멱등성 키가 없거나 공백이면 요청에 실패한다")
    void rejectInvalidIdempotencyKey(String key) {
        BusinessException exception =
                assertThrows(
                        BusinessException.class,
                        () -> new CreateOrderCommand(USER_ID, CART_ITEM_IDS, key));

        assertEquals(CommonErrorCode.INVALID_PARAMETER, exception.getErrorCode());
    }

    @Test
    @DisplayName("멱등성 키가 100자이면 요청에 성공한다")
    void allowMaximumLengthKey() {
        String key = "a".repeat(100);

        assertDoesNotThrow(() -> new CreateOrderCommand(USER_ID, CART_ITEM_IDS, key));
    }

    @Test
    @DisplayName("멱등성 키가 100자를 초과하면 요청에 실패한다")
    void rejectTooLongIdempotencyKey() {
        String key = "a".repeat(101);

        BusinessException exception =
                assertThrows(
                        BusinessException.class,
                        () -> new CreateOrderCommand(USER_ID, CART_ITEM_IDS, key));

        assertEquals(CommonErrorCode.INVALID_PARAMETER, exception.getErrorCode());
    }

    @Test
    @DisplayName("동일한 장바구니 항목은 순서와 관계없이 동일한 해시를 생성한다")
    void generateSameHashRegardlessOfOrder() {
        CreateOrderCommand first = new CreateOrderCommand(USER_ID, List.of(10L, 20L, 30L), KEY);

        CreateOrderCommand second = new CreateOrderCommand(USER_ID, List.of(30L, 10L, 20L), KEY);

        assertEquals(first.generateRequestHash(), second.generateRequestHash());
    }

    @Test
    @DisplayName("서로 다른 장바구니 항목은 다른 해시를 생성한다")
    void generateDifferentHashForDifferentItems() {
        CreateOrderCommand first = new CreateOrderCommand(USER_ID, List.of(10L, 20L), KEY);

        CreateOrderCommand second = new CreateOrderCommand(USER_ID, List.of(10L, 30L), KEY);

        assertNotEquals(first.generateRequestHash(), second.generateRequestHash());
    }

    @Test
    @DisplayName("멱등성 키가 달라도 주문 항목이 같으면 동일한 요청 해시를 생성한다")
    void generateSameHashForDifferentKeys() {
        CreateOrderCommand first = new CreateOrderCommand(USER_ID, CART_ITEM_IDS, "key-1");

        CreateOrderCommand second = new CreateOrderCommand(USER_ID, CART_ITEM_IDS, "key-2");

        assertEquals(first.generateRequestHash(), second.generateRequestHash());
    }

    @Test
    @DisplayName("원본 목록을 변경해도 주문 요청 데이터는 변경되지 않는다")
    void maintainImmutableCartItemIds() {
        List<Long> originalIds = new ArrayList<>(CART_ITEM_IDS);

        CreateOrderCommand command = new CreateOrderCommand(USER_ID, originalIds, KEY);

        String originalHash = command.generateRequestHash();

        originalIds.add(30L);

        assertEquals(CART_ITEM_IDS, command.cartItemIds());
        assertEquals(originalHash, command.generateRequestHash());
    }
}
