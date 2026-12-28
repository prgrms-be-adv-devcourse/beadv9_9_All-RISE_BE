package com.zari.seat.api;

import com.zari.seat.api.dto.CreateScheduleSeatsCommand;

public interface SeatCommandApi {

    /** 회차의 좌석을 한 번에 만든다. 같은 명세로 다시 부르면 변화 없이 성공한다. */
    void createScheduleSeats(CreateScheduleSeatsCommand command);
}
