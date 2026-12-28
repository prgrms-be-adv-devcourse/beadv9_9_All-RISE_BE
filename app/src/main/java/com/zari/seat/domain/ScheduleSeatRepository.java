package com.zari.seat.domain;

import java.util.Optional;

public interface ScheduleSeatRepository {

    ScheduleSeat save(ScheduleSeat scheduleSeat);

    Optional<ScheduleSeat> findById(Long id);
}
