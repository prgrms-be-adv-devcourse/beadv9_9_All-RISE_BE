package com.zari.seat.application;

import com.zari.common.exception.BusinessException;
import com.zari.seat.api.dto.CreateScheduleSeatsCommand;
import com.zari.seat.api.dto.ScheduleSeatSpec;
import com.zari.seat.domain.ScheduleSeat;
import com.zari.seat.domain.ScheduleSeatRepository;
import com.zari.seat.domain.SeatErrorCode;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ScheduleSeatService {

    private final ScheduleSeatRepository scheduleSeatRepository;

    @Transactional
    public void create(CreateScheduleSeatsCommand command) {
        validate(command);

        List<ScheduleSeat> existing =
                scheduleSeatRepository.findAllByScheduleId(command.scheduleId());
        if (existing.isEmpty()) {
            scheduleSeatRepository.saveAll(toScheduleSeats(command));
            return;
        }
        // 이 메서드는 생성만 책임진다. 좌석을 더하거나 고치는 요청은 받지 않는다
        if (!isSameSpec(existing, command.seats())) {
            throw new BusinessException(SeatErrorCode.SCHEDULE_SEATS_ALREADY_CREATED);
        }
    }

    private void validate(CreateScheduleSeatsCommand command) {
        if (command == null
                || command.scheduleId() == null
                || command.seats() == null
                || command.seats().isEmpty()) {
            throw new BusinessException(SeatErrorCode.INVALID_SCHEDULE_SEAT_SPEC);
        }
        Set<Long> venueSeatIds = new HashSet<>();
        for (ScheduleSeatSpec spec : command.seats()) {
            if (spec == null
                    || spec.venueSeatId() == null
                    || spec.venueSectionId() == null
                    || spec.grade() == null
                    || spec.grade().isBlank()
                    || spec.grade().length() > ScheduleSeat.GRADE_MAX_LENGTH
                    || spec.price() == null
                    || spec.price() < 0
                    || !venueSeatIds.add(spec.venueSeatId())) {
                throw new BusinessException(SeatErrorCode.INVALID_SCHEDULE_SEAT_SPEC);
            }
        }
    }

    private boolean isSameSpec(List<ScheduleSeat> existing, List<ScheduleSeatSpec> specs) {
        if (existing.size() != specs.size()) {
            return false;
        }
        Map<Long, ScheduleSeat> seatsByVenueSeatId =
                existing.stream()
                        .collect(
                                Collectors.toMap(
                                        ScheduleSeat::getVenueSeatId, Function.identity()));
        return specs.stream()
                .allMatch(spec -> {
                    ScheduleSeat seat = seatsByVenueSeatId.get(spec.venueSeatId());
                    return seat != null
                            && seat.hasSameSpec(spec.venueSectionId(), spec.grade(), spec.price());
                });
    }

    private List<ScheduleSeat> toScheduleSeats(CreateScheduleSeatsCommand command) {
        return command.seats().stream()
                .map(spec ->
                        ScheduleSeat.create(
                                command.scheduleId(),
                                spec.venueSeatId(),
                                spec.venueSectionId(),
                                spec.grade(),
                                spec.price()))
                .toList();
    }
}
