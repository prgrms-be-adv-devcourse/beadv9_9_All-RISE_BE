package com.zari.seat.infrastructure;

import com.zari.seat.domain.ScheduleSeat;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScheduleSeatJpaRepository extends JpaRepository<ScheduleSeat, Long> {

    List<ScheduleSeat> findAllByScheduleId(Long scheduleId);
}
