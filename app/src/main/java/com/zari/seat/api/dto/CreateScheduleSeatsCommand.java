package com.zari.seat.api.dto;

import java.util.List;

public record CreateScheduleSeatsCommand(Long scheduleId, List<ScheduleSeatSpec> seats) {}
