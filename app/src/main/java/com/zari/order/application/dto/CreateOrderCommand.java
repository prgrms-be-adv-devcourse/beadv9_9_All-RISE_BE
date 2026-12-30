package com.zari.order.application.dto;

import com.zari.common.crypto.HashUtils;
import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import com.zari.order.domain.exception.OrderErrorCode;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

public record CreateOrderCommand(Long userId, List<Long> cartItemIds, String idempotencyKey) {

    private static final int MAX_IDEMPOTENCY_KEY_LENGTH = 100;

    public CreateOrderCommand {
        validateUserId(userId);
        validateCartItemIds(cartItemIds);
        validateIdempotencyKey(idempotencyKey);

        cartItemIds = List.copyOf(cartItemIds);
    }

    private static void validateUserId(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException(CommonErrorCode.INVALID_PARAMETER);
        }
    }

    private static void validateCartItemIds(List<Long> cartItemIds) {
        if (cartItemIds == null || cartItemIds.isEmpty()) {
            throw new BusinessException(OrderErrorCode.ORDER_EMPTY);
        }

        if (cartItemIds.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new BusinessException(CommonErrorCode.INVALID_PARAMETER);
        }

        if (new HashSet<>(cartItemIds).size() != cartItemIds.size()) {
            throw new BusinessException(OrderErrorCode.ORDER_ITEM_DUPLICATED);
        }
    }

    private static void validateIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null
                || idempotencyKey.isBlank()
                || idempotencyKey.length() > MAX_IDEMPOTENCY_KEY_LENGTH) {
            throw new BusinessException(CommonErrorCode.INVALID_PARAMETER);
        }
    }

    // 장바구니 항목 ID를 정렬하여 멱등성 검증용 요청 해시 생성
    public String generateRequestHash() {
        String normalizedIds =
                cartItemIds.stream().sorted().map(String::valueOf).collect(Collectors.joining(","));

        return HashUtils.sha256(normalizedIds);
    }
}
