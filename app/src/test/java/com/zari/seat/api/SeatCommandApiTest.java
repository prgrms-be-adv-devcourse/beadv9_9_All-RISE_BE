package com.zari.seat.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.zari.TestcontainersConfiguration;
import com.zari.common.exception.BusinessException;
import com.zari.seat.api.dto.CreateScheduleSeatsCommand;
import com.zari.seat.api.dto.ScheduleSeatSpec;
import com.zari.seat.domain.ScheduleSeat;
import com.zari.seat.domain.ScheduleSeatStatus;
import com.zari.seat.domain.SeatErrorCode;
import com.zari.seat.infrastructure.ScheduleSeatJpaRepository;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

// 롤백을 직접 확인해야 해서 테스트에 트랜잭션을 걸지 않고, 끝날 때마다 테이블을 비운다
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SeatCommandApiTest {

    private static final Long SCHEDULE_ID = 10L;

    @Autowired private SeatCommandApi seatCommandApi;
    @Autowired private ScheduleSeatJpaRepository jpaRepository;

    @AfterEach
    void tearDown() {
        jpaRepository.deleteAll();
    }

    @Test
    @DisplayName("회차 좌석을 생성하면 명세대로 예매 가능 상태로 저장된다")
    void create() {
        // given
        CreateScheduleSeatsCommand command =
                command(
                        new ScheduleSeatSpec(1L, 100L, "VIP", 170_000L),
                        new ScheduleSeatSpec(2L, 101L, "R", 140_000L));

        // when
        seatCommandApi.createScheduleSeats(command);

        // then
        List<ScheduleSeat> seats = jpaRepository.findAllByScheduleId(SCHEDULE_ID);
        assertThat(seats)
                .extracting(
                        ScheduleSeat::getVenueSeatId,
                        ScheduleSeat::getVenueSectionId,
                        ScheduleSeat::getGrade,
                        ScheduleSeat::getPrice,
                        ScheduleSeat::getStatus)
                .containsExactlyInAnyOrder(
                        tuple(1L, 100L, "VIP", 170_000L, ScheduleSeatStatus.AVAILABLE),
                        tuple(2L, 101L, "R", 140_000L, ScheduleSeatStatus.AVAILABLE));
    }

    @Test
    @DisplayName("같은 명세로 다시 요청하면 좌석이 늘지 않고 성공한다")
    void createAgainWithSameSpec() {
        // given
        CreateScheduleSeatsCommand command =
                command(
                        new ScheduleSeatSpec(1L, 100L, "VIP", 170_000L),
                        new ScheduleSeatSpec(2L, 100L, "VIP", 170_000L));
        seatCommandApi.createScheduleSeats(command);

        // when, then
        assertThatCode(() -> seatCommandApi.createScheduleSeats(command))
                .doesNotThrowAnyException();
        assertThat(jpaRepository.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("가격이 다른 명세로 다시 요청하면 실패하고 기존 좌석은 그대로다")
    void createAgainWithDifferentPrice() {
        // given
        seatCommandApi.createScheduleSeats(
                command(new ScheduleSeatSpec(1L, 100L, "VIP", 170_000L)));

        // when, then
        assertAlreadyCreated(command(new ScheduleSeatSpec(1L, 100L, "VIP", 150_000L)));
        assertThat(jpaRepository.findAllByScheduleId(SCHEDULE_ID))
                .extracting(ScheduleSeat::getPrice)
                .containsExactly(170_000L);
    }

    @Test
    @DisplayName("좌석이 더 많은 명세로 다시 요청하면 실패하고 좌석이 늘지 않는다")
    void createAgainWithMoreSeats() {
        // given
        seatCommandApi.createScheduleSeats(
                command(new ScheduleSeatSpec(1L, 100L, "VIP", 170_000L)));

        // when, then
        assertAlreadyCreated(
                command(
                        new ScheduleSeatSpec(1L, 100L, "VIP", 170_000L),
                        new ScheduleSeatSpec(2L, 100L, "VIP", 170_000L)));
        assertThat(jpaRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("좌석이 더 적은 명세로 다시 요청하면 실패한다")
    void createAgainWithFewerSeats() {
        // given
        seatCommandApi.createScheduleSeats(
                command(
                        new ScheduleSeatSpec(1L, 100L, "VIP", 170_000L),
                        new ScheduleSeatSpec(2L, 100L, "VIP", 170_000L)));

        // when, then
        assertAlreadyCreated(command(new ScheduleSeatSpec(1L, 100L, "VIP", 170_000L)));
        assertThat(jpaRepository.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("좌석 목록이 비어 있으면 거절한다")
    void createWithEmptySeats() {
        // when, then
        assertInvalidSpec(new CreateScheduleSeatsCommand(SCHEDULE_ID, List.of()));
    }

    @Test
    @DisplayName("같은 물리 좌석이 두 번 들어 있으면 거절하고 아무것도 저장하지 않는다")
    void createWithDuplicatedVenueSeat() {
        // when, then
        assertInvalidSpec(
                command(
                        new ScheduleSeatSpec(1L, 100L, "VIP", 170_000L),
                        new ScheduleSeatSpec(1L, 100L, "VIP", 170_000L)));
        assertThat(jpaRepository.count()).isZero();
    }

    @Test
    @DisplayName("빠진 값이나 음수 가격이 있으면 거절한다")
    void createWithInvalidValue() {
        // when, then
        assertInvalidSpec(command(new ScheduleSeatSpec(1L, null, "VIP", 170_000L)));
        assertInvalidSpec(command(new ScheduleSeatSpec(1L, 100L, "VIP", -1L)));
        assertThat(jpaRepository.count()).isZero();
    }

    // saveAll 한 번이 이미 한 트랜잭션이라, 이 테스트는 서비스의 @Transactional이 없어도 통과한다.
    // 서비스에서 저장이 여러 번으로 나뉘면 그 경계를 검증하도록 보강한다
    @Test
    @DisplayName("저장 도중 실패하면 앞서 저장한 좌석도 남지 않는다")
    void rollbackWhenSaveFails() {
        // given: 검사는 통과하지만 두 번째 좌석의 등급이 컬럼 길이를 넘어 DB가 거절한다
        CreateScheduleSeatsCommand command =
                command(
                        new ScheduleSeatSpec(1L, 100L, "VIP", 170_000L),
                        new ScheduleSeatSpec(2L, 100L, "V".repeat(300), 170_000L));

        // when, then
        assertThatThrownBy(() -> seatCommandApi.createScheduleSeats(command))
                .isInstanceOf(RuntimeException.class);
        assertThat(jpaRepository.count()).isZero();
    }

    private CreateScheduleSeatsCommand command(ScheduleSeatSpec... specs) {
        return new CreateScheduleSeatsCommand(SCHEDULE_ID, List.of(specs));
    }

    private void assertInvalidSpec(CreateScheduleSeatsCommand command) {
        assertThatThrownBy(() -> seatCommandApi.createScheduleSeats(command))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(SeatErrorCode.INVALID_SCHEDULE_SEAT_SPEC);
    }

    private void assertAlreadyCreated(CreateScheduleSeatsCommand command) {
        assertThatThrownBy(() -> seatCommandApi.createScheduleSeats(command))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(SeatErrorCode.SCHEDULE_SEATS_ALREADY_CREATED);
    }
}
