package com.zari.seat.infrastructure;

import com.zari.seat.domain.ScheduleSeat;
import com.zari.seat.domain.ScheduleSeatRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ScheduleSeatRepositoryAdapter implements ScheduleSeatRepository {

    private final ScheduleSeatJpaRepository jpaRepository;

    @Override
    public ScheduleSeat save(ScheduleSeat scheduleSeat) {
        return jpaRepository.save(scheduleSeat);
    }

    @Override
    public Optional<ScheduleSeat> findById(Long id) {
        return jpaRepository.findById(id);
    }

    @Override
    public List<ScheduleSeat> saveAll(List<ScheduleSeat> scheduleSeats) {
        return jpaRepository.saveAll(scheduleSeats);
    }

    @Override
    public List<ScheduleSeat> findAllByScheduleId(Long scheduleId) {
        return jpaRepository.findAllByScheduleId(scheduleId);
    }
}
