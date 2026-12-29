package com.zari.order.infrastructure.adapter;

import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import com.zari.order.application.port.SeatPort;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile({"local", "test"})
@RequiredArgsConstructor
public class FakeSeatAdapter implements SeatPort {

    private static final int HOLD_MINUTES = 8;

    private final Clock clock;

    // 회차 좌석별 현재 선점 정보
    private final Map<Long, Held> current = new HashMap<>();

    // 테스트용 회차 좌석 정보
    private final Map<Long, SeatInfo> seatInfos = new HashMap<>();

    // 동일 회차에서 해당 회원의 유효 선점 좌석 수 조회
    @Override
    public synchronized int countHeld(Long userId, Long scheduleId) {
        LocalDateTime now = LocalDateTime.now(clock);

        return (int)
                current.values().stream()
                        .filter(held -> userId.equals(held.userId()))
                        .filter(held -> scheduleId.equals(held.scheduleId()))
                        .filter(held -> held.expiresAt().isAfter(now))
                        .count();
    }

    // 요청한 좌석 일괄 선점
    @Override
    public synchronized Map<Long, Held> holdAll(Long userId, Long scheduleId, List<Long> seatIds) {
        LocalDateTime now = LocalDateTime.now(clock);

        List<Long> unavailable =
                seatIds.stream()
                        .filter(id ->
                                current.containsKey(id) && current.get(id).expiresAt().isAfter(now))
                        .toList();

        if (!unavailable.isEmpty()) {
            throw new BusinessException(
                    CommonErrorCode.INVALID_STATE, "이미 선점된 좌석입니다. " + unavailable);
        }

        Map<Long, Held> result = new HashMap<>();

        for (Long id : seatIds) {
            SeatInfo seatInfo =
                    seatInfos.computeIfAbsent(
                            id, key -> new SeatInfo(scheduleId, key, "VIP", 50000L));

            if (!scheduleId.equals(seatInfo.scheduleId())) {
                throw new BusinessException(
                        CommonErrorCode.INVALID_PARAMETER, "해당 회차에 속하지 않는 좌석입니다.");
            }

            Held held =
                    new Held(
                            UUID.randomUUID(),
                            scheduleId,
                            userId,
                            seatInfo.venueSeatId(),
                            now,
                            now.plusMinutes(HOLD_MINUTES),
                            seatInfo.seatGrade(),
                            seatInfo.price());

            result.put(id, held);
        }

        current.putAll(result);

        return result;
    }

    // 좌석 상세 정보 및 선점 유효 여부 조회
    @Override
    public synchronized Map<Long, Detail> describe(Long userId, List<HoldKey> holds) {
        Map<Long, Detail> result = new HashMap<>();
        LocalDateTime now = LocalDateTime.now(clock);

        for (HoldKey key : holds) {
            Long seatId = key.scheduleSeatId();
            Held held = current.get(seatId);
            SeatInfo seatInfo = seatInfos.get(seatId);

            if (seatInfo == null) {
                throw new BusinessException(CommonErrorCode.DATA_NOT_FOUND, "좌석 정보를 찾을 수 없습니다.");
            }

            String invalidReason = null;

            if (held == null) {
                invalidReason = "HOLD_NOT_FOUND";
            } else if (!userId.equals(held.userId()) || !key.holdId().equals(held.holdId())) {
                invalidReason = "HOLD_MISMATCH";
            } else if (!held.expiresAt().isAfter(now)) {
                invalidReason = "EXPIRED";
            }

            boolean active = invalidReason == null;

            result.put(
                    seatId,
                    new Detail(
                            seatInfo.scheduleId(),
                            seatInfo.venueSeatId(),
                            seatInfo.seatGrade(),
                            seatInfo.price(),
                            active ? held.expiresAt() : null,
                            active,
                            invalidReason));
        }

        return result;
    }

    // 회원, 좌석, 선점 ID가 일치하는 유효 선점만 해제
    @Override
    public synchronized void releaseMatching(Long userId, List<HoldKey> holds) {
        LocalDateTime now = LocalDateTime.now(clock);

        for (HoldKey key : holds) {
            Held held = current.get(key.scheduleSeatId());

            if (held != null
                    && userId.equals(held.userId())
                    && key.holdId().equals(held.holdId())
                    && held.expiresAt().isAfter(now)) {
                current.remove(key.scheduleSeatId());
            }
        }
    }

    // 테스트용 좌석 기본 정보
    private record SeatInfo(Long scheduleId, Long venueSeatId, String seatGrade, long price) {}
}
