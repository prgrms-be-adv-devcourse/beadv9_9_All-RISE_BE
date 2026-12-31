package com.zari.order.application;

import com.zari.common.exception.BusinessException;
import com.zari.order.application.port.PerformancePort;
import com.zari.order.application.port.SeatPort;
import com.zari.order.application.port.SeatPort.HoldKey;
import com.zari.order.application.port.SellerPort;
import com.zari.order.domain.entity.CartItem;
import com.zari.order.domain.entity.OrderItem;
import com.zari.order.domain.exception.OrderErrorCode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OrderSnapshotFactory {

    private final SeatPort seatPort;
    private final PerformancePort performancePort;
    private final SellerPort sellerPort;
    private final Clock clock;

    // 주문 대상 좌석 검증 및 주문 스냅샷 생성
    public List<OrderItem.Snapshot> create(Long userId, List<CartItem> cartItems) {
        Map<Long, SeatPort.Detail> seats = getValidatedSeats(userId, cartItems);

        Map<Long, PerformancePort.ScheduleDetail> schedules = getSchedules(seats);

        Map<Long, String> seatLabels = getSeatLabels(seats);

        Map<Long, String> sellerNames = getSellerNames(schedules);

        return cartItems.stream()
                .map(item -> {
                    SeatPort.Detail seat = seats.get(item.getScheduleSeatId());
                    PerformancePort.ScheduleDetail schedule = schedules.get(seat.scheduleId());

                    return createSnapshot(
                            item,
                            seat,
                            schedule,
                            seatLabels.get(seat.venueSeatId()),
                            sellerNames.get(schedule.sellerId()));
                })
                .toList();
    }

    // 좌석 선점 정보 일괄 조회 및 검증
    private Map<Long, SeatPort.Detail> getValidatedSeats(Long userId, List<CartItem> cartItems) {
        List<HoldKey> holdKeys =
                cartItems.stream()
                        .map(item -> new HoldKey(item.getScheduleSeatId(), item.getHoldId()))
                        .toList();

        Map<Long, SeatPort.Detail> seats = seatPort.describe(userId, holdKeys);

        LocalDateTime now = LocalDateTime.now(clock);
        for (CartItem item : cartItems) {
            validateSeat(seats.get(item.getScheduleSeatId()), now);
        }
        return seats;
    }

    // 개별 좌석의 선점 상태, 만료 시간 및 가격 검증
    private void validateSeat(SeatPort.Detail seat, LocalDateTime now) {
        if (seat == null) {
            throw new BusinessException(OrderErrorCode.ORDER_INVALID_HOLD);
        }

        if ("EXPIRED".equals(seat.invalidReason())) {
            throw new BusinessException(OrderErrorCode.CART_ITEM_EXPIRED);
        }

        if (!seat.active()) {
            throw new BusinessException(OrderErrorCode.ORDER_INVALID_HOLD);
        }

        if (seat.holdExpiresAt() == null || !now.isBefore(seat.holdExpiresAt())) {
            throw new BusinessException(OrderErrorCode.CART_ITEM_EXPIRED);
        }

        if (seat.price() < 0) {
            throw new BusinessException(OrderErrorCode.ORDER_INVALID_PRICE);
        }
    }

    // 공연 및 회차 정보 일괄 조회
    private Map<Long, PerformancePort.ScheduleDetail> getSchedules(
            Map<Long, SeatPort.Detail> seats) {

        Set<Long> scheduleIds =
                seats.values().stream()
                        .map(SeatPort.Detail::scheduleId)
                        .collect(Collectors.toSet());

        Map<Long, PerformancePort.ScheduleDetail> schedules =
                performancePort.findScheduleDetails(scheduleIds);

        if (scheduleIds.stream().anyMatch(id -> schedules.get(id) == null)) {
            throw new IllegalStateException("공연 또는 좌석 정보가 누락되었습니다.");
        }

        // 주문 대상 회차의 예매 가능 기간 검증
        LocalDateTime now = LocalDateTime.now(clock);

        for (Long scheduleId : scheduleIds) {
            schedules.get(scheduleId).validateBookingPeriod(now);
        }

        return schedules;
    }

    // 공연장 좌석명 일괄 조회
    private Map<Long, String> getSeatLabels(Map<Long, SeatPort.Detail> seats) {
        Set<Long> venueSeatIds =
                seats.values().stream()
                        .map(SeatPort.Detail::venueSeatId)
                        .collect(Collectors.toSet());

        Map<Long, String> seatLabels = performancePort.findSeatLabels(venueSeatIds);

        if (venueSeatIds.stream().anyMatch(id -> seatLabels.get(id) == null)) {
            throw new IllegalStateException("공연 또는 좌석 정보가 누락되었습니다.");
        }

        return seatLabels;
    }

    // 판매자 상호명 일괄 조회
    private Map<Long, String> getSellerNames(Map<Long, PerformancePort.ScheduleDetail> schedules) {

        Set<Long> sellerIds =
                schedules.values().stream()
                        .map(PerformancePort.ScheduleDetail::sellerId)
                        .collect(Collectors.toSet());

        Map<Long, String> sellerNames = sellerPort.findSellerNames(sellerIds);

        if (sellerIds.stream().anyMatch(id -> sellerNames.get(id) == null)) {
            throw new IllegalStateException("판매자 정보가 누락되었습니다.");
        }

        return sellerNames;
    }

    // 개별 주문 항목의 스냅샷 생성
    private OrderItem.Snapshot createSnapshot(
            CartItem item,
            SeatPort.Detail seat,
            PerformancePort.ScheduleDetail schedule,
            String seatLabel,
            String sellerName) {

        return new OrderItem.Snapshot(
                item.getScheduleSeatId(),
                item.getHoldId(),
                schedule.performanceId(),
                seat.scheduleId(),
                schedule.sellerId(),
                schedule.performanceTitle(),
                sellerName,
                schedule.venueName(),
                schedule.scheduleStartAt(),
                seatLabel,
                seat.seatGrade(),
                seat.price(),
                seat.holdExpiresAt());
    }
}
