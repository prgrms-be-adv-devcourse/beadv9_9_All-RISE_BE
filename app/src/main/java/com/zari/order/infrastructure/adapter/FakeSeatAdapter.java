package com.zari.order.infrastructure.adapter;

import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import com.zari.order.application.port.SeatPort;
import com.zari.order.domain.exception.OrderErrorCode;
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

    private final Clock clock;

    // 회차별 좌석 선점 정보
    // 현재 좌석별 선점 정보
    private final Map<Long, Held> holds = new HashMap<>();

    // 선점 ID별 과거 선점 이력
    private final Map<UUID, Held> holdHistory = new HashMap<>();

    // 테스트용 회차별 좌석 재고
    private final Map<Long, FakeSeat> scheduleSeats =
            Map.of(
                    10L, new FakeSeat(1L, "A-10"),
                    11L, new FakeSeat(1L, "A-11"),
                    12L, new FakeSeat(1L, "A-12"),
                    13L, new FakeSeat(1L, "A-13"),
                    14L, new FakeSeat(1L, "A-14"),
                    15L, new FakeSeat(2L, "A-10"),
                    16L, new FakeSeat(2L, "A-11"),
                    17L, new FakeSeat(2L, "A-12"),
                    18L, new FakeSeat(2L, "A-13"),
                    19L, new FakeSeat(2L, "A-14"));

    // 테스트용 회차 및 물리적 좌석 정보
    private record FakeSeat(Long scheduleId, String seatLabel) {}

    @Override
    public void lockMember(Long userId) {
        // 실제 좌석 연동 전까지 동시성 제어 생략
    }

    // 회원의 동일 회차 내 유효한 선점 좌석 수 조회
    @Override
    public int countOccupied(Long userId, Long scheduleId) {
        LocalDateTime now = LocalDateTime.now(clock);

        return (int)
                holds.values().stream()
                        .filter(held -> held.userId().equals(userId))
                        .filter(held -> held.scheduleId().equals(scheduleId))
                        .filter(held -> held.expiresAt().isAfter(now))
                        .count();
    }

    // 회차별 좌석 존재 여부 및 선점 가능 여부 검증 후 일괄 선점
    @Override
    public Map<Long, Held> holdAll(Long userId, Long scheduleId, List<Long> seatIds) {
        LocalDateTime now = LocalDateTime.now(clock);
        Map<Long, Held> result = new HashMap<>();

        for (Long id : seatIds) {
            FakeSeat seat = scheduleSeats.get(id);

            // 존재하지 않는 좌석 검증
            if (seat == null) {
                throw new BusinessException(CommonErrorCode.DATA_NOT_FOUND);
            }

            // 요청한 회차에 속하는 좌석인지 검증
            if (!seat.scheduleId().equals(scheduleId)) {
                throw new BusinessException(CommonErrorCode.INVALID_PARAMETER);
            }

            // 해당 회차 좌석의 기존 선점 여부 검증
            Held existing = holds.get(id);

            if (existing != null && existing.expiresAt().isAfter(now)) {
                throw new BusinessException(OrderErrorCode.SEAT_HOLD_FAILED);
            }

            result.put(
                    id,
                    new Held(
                            UUID.randomUUID(),
                            scheduleId,
                            userId,
                            now,
                            now.plusMinutes(5),
                            seat.seatLabel(),
                            "VIP",
                            50000L));
        }

        // 모든 좌석 검증 성공 후 일괄 저장
        holds.putAll(result);

        // 재선점 이후에도 기존 선점 정보를 조회할 수 있도록 이력 저장
        result.values().forEach(held -> holdHistory.put(held.holdId(), held));

        return result;
    }

    // 장바구니 좌석의 공연, 회차, 가격 및 선점 정보 조회
    @Override
    public Map<Long, Detail> describe(Long userId, List<HoldKey> keys) {
        Map<Long, Detail> result = new HashMap<>();
        LocalDateTime now = LocalDateTime.now(clock);

        for (HoldKey key : keys) {
            // 기존 선점 이력 조회
            Held held = holdHistory.get(key.holdId());

            if (held == null || !held.userId().equals(userId)) {
                continue;
            }

            // 현재 좌석 선점 정보 조회
            Held current = holds.get(key.scheduleSeatId());

            // 기존 선점과 현재 선점이 동일하고 만료되지 않은 경우에만 유효
            boolean active =
                    current != null
                            && current.holdId().equals(key.holdId())
                            && held.expiresAt().isAfter(now);

            result.put(
                    key.scheduleSeatId(),
                    new Detail(
                            1L,
                            "테스트 공연",
                            held.scheduleId(),
                            now.plusDays(7),
                            held.seatLabel(),
                            held.seatGrade(),
                            held.price(),
                            held.expiresAt(),
                            active));
        }

        return result;
    }

    // 회원 ID와 선점 ID가 일치하는 좌석의 선점 해제
    @Override
    public void releaseMatching(Long userId, List<HoldKey> keys) {
        for (HoldKey key : keys) {
            Held held = holds.get(key.scheduleSeatId());

            if (held != null
                    && held.userId().equals(userId)
                    && held.holdId().equals(key.holdId())) {
                holds.remove(key.scheduleSeatId());
            }
        }
    }
}
