package com.zari.order.application.dto;

import java.time.LocalDateTime;
import java.util.List;

public record CartResult(Long cartId, List<Item> items, long totalAmount) {
    public record Item(
            Long cartItemId,
            Long scheduleSeatId,
            Long performanceId,
            String performanceTitle,
            Long scheduleId,
            LocalDateTime scheduleStartAt,
            String seatLabel,
            String seatGrade,
            long price,
            LocalDateTime holdExpiresAt,
            boolean expired) {}

    public record Added(
            Long cartItemId,
            Long scheduleSeatId,
            String seatLabel,
            String seatGrade,
            long price,
            LocalDateTime holdExpiresAt) {}
}
