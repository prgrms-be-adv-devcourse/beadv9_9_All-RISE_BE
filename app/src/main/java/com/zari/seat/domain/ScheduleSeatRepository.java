package com.zari.seat.domain;

import java.util.List;
import java.util.Optional;

public interface ScheduleSeatRepository {

    ScheduleSeat save(ScheduleSeat scheduleSeat);

    Optional<ScheduleSeat> findById(Long id);

    List<ScheduleSeat> saveAll(List<ScheduleSeat> scheduleSeats);

    List<ScheduleSeat> findAllByScheduleId(Long scheduleId);
}
