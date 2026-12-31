package com.zari.order.infrastructure.adapter;

import com.zari.order.application.port.PerformancePort;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile({"local", "test"})
public class FakePerformanceAdapter implements PerformancePort {

    private static final int DEFAULT_BOOKING_LIMIT = 8;

    private final LocalDateTime scheduleStartAt;

    public FakePerformanceAdapter(Clock clock) {
        this.scheduleStartAt = LocalDateTime.now(clock).plusDays(7);
    }

    Long sellerId = 1L;
    String venueName = "테스트 공연장";

    // 테스트용 공연 및 회차 정보 일괄 조회
    @Override
    public Map<Long, ScheduleDetail> findScheduleDetails(Set<Long> scheduleIds) {
        Map<Long, ScheduleDetail> result = new HashMap<>();

        for (Long scheduleId : scheduleIds) {
            result.put(
                    scheduleId,
                    new ScheduleDetail(
                            1L,
                            "테스트 공연",
                            scheduleId,
                            scheduleStartAt,
                            DEFAULT_BOOKING_LIMIT,
                            sellerId,
                            venueName,
                            scheduleStartAt.minusDays(14),
                            scheduleStartAt.minusHours(1)));
        }

        return result;
    }

    // 테스트용 좌석 표시 이름 일괄 조회
    @Override
    public Map<Long, String> findSeatLabels(Set<Long> venueSeatIds) {
        Map<Long, String> result = new HashMap<>();

        for (Long venueSeatId : venueSeatIds) {
            result.put(venueSeatId, "A-" + venueSeatId);
        }

        return result;
    }
}
