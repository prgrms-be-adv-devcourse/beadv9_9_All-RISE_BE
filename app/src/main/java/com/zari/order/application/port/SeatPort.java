package com.zari.order.application.port;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 모든 변경은 장바구니와 같은 트랜잭션에 참여한다. */
public interface SeatPort {
    // 회원별 변경 직렬화. 장바구니 최초 생성도 보호하도록 트랜잭션 종료까지 유지한다.
    void lockMember(Long userId);

    // 해당 회차의 취소 제외 결제 완료 수와 살아 있는 선점 수. 동일 좌석은 한 번만 센다.
    int countOccupied(Long userId, Long scheduleId);

    // 판매 가능 회차, 좌석 소속, 가용 상태를 원자적으로 검사하고 모두 선점한다.
    // 실패 시 실패 좌석 ID를 담은 예외를 던진다. 시간은 DB 저장 정밀도에 맞춘다.
    Map<Long, Held> holdAll(Long userId, Long scheduleId, List<Long> seatIds);

    // 기존 선점 기준으로 조회한다. 만료되거나 재선점된 좌석도 원래 만료 시각을 반환한다.
    Map<Long, Detail> describe(Long userId, List<HoldKey> holds);

    // 회원, 좌석, 선점 시작 시각이 모두 일치하는 유효 선점만 조건부 해제한다.
    // 이미 만료되거나 재선점된 경우 건너뛰고 실제 처리 오류는 예외로 전달한다.
    void releaseMatching(Long userId, List<HoldKey> holds);

    record HoldKey(Long scheduleSeatId, UUID holdId) {}

    record Held(
            UUID holdId,
            Long scheduleId,
            Long userId,
            LocalDateTime startedAt,
            LocalDateTime expiresAt,
            String seatLabel,
            String seatGrade,
            long price) {}

    record Detail(
            Long performanceId,
            String performanceTitle,
            Long scheduleId,
            LocalDateTime scheduleStartAt,
            String seatLabel,
            String seatGrade,
            long price,
            LocalDateTime holdExpiresAt,
            boolean active) {}
}
