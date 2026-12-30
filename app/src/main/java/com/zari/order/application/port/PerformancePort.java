package com.zari.order.application.port;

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
            String venueName) {}
}
