package com.zari.order.application.port;

import com.zari.common.exception.BusinessException;
import com.zari.order.domain.exception.OrderErrorCode;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;

public interface PerformancePort {

    // 회차 ID 목록으로 공연 및 회차 정보 일괄 조회
    Map<Long, ScheduleDetail> findScheduleDetails(Set<Long> scheduleIds);

    // 공연장 좌석 ID 목록으로 좌석 표시 이름 일괄 조회
    Map<Long, String> findSeatLabels(Set<Long> venueSeatIds);

    record ScheduleDetail(
            Long performanceId,
            String performanceTitle,
            Long scheduleId,
            LocalDateTime scheduleStartAt,
            int bookingLimit,
            Long sellerId,
            String venueName,
            LocalDateTime bookingStartAt,
            LocalDateTime bookingEndAt) {

        // 예매 시작 시각부터 종료 시각 직전까지 허용
        public void validateBookingPeriod(LocalDateTime now) {
            if (now.isBefore(bookingStartAt)) {
                throw new BusinessException(OrderErrorCode.BOOKING_NOT_STARTED);
            }

            if (!now.isBefore(bookingEndAt)) {
                throw new BusinessException(OrderErrorCode.BOOKING_CLOSED);
            }
        }
    }
}
