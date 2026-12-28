package com.zari.seat.api;

import com.zari.seat.api.dto.CreateScheduleSeatsCommand;
import com.zari.seat.application.ScheduleSeatService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// 다른 도메인은 SeatCommandApi로만 쓰도록 public을 붙이지 않는다
@Component
@RequiredArgsConstructor
class SeatCommandApiAdapter implements SeatCommandApi {

    private final ScheduleSeatService scheduleSeatService;

    @Override
    public void createScheduleSeats(CreateScheduleSeatsCommand command) {
        scheduleSeatService.create(command);
    }
}
