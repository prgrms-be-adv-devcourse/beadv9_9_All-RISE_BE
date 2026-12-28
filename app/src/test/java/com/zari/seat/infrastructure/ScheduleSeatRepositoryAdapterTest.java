package com.zari.seat.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zari.TestcontainersConfiguration;
import com.zari.seat.domain.ScheduleSeat;
import com.zari.seat.domain.ScheduleSeatRepository;
import com.zari.seat.domain.ScheduleSeatStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

// @DataJpaTest는 Spring Data 인터페이스만 띄워서 Adapter를 직접 불러온다
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TestcontainersConfiguration.class, ScheduleSeatRepositoryAdapter.class})
class ScheduleSeatRepositoryAdapterTest {

    @Autowired private ScheduleSeatRepository repository;
    @Autowired private TestEntityManager em;

    @Test
    @DisplayName("저장한 회차 좌석을 다시 조회하면 속성과 상태가 그대로다")
    void saveAndFind() {
        // given
        ScheduleSeat seat = ScheduleSeat.create(10L, 1L, 100L, "VIP", 170_000L);

        // when
        Long id = repository.save(seat).getId();
        em.flush();
        em.clear();
        ScheduleSeat found = repository.findById(id).orElseThrow();

        // then
        assertThat(found.getScheduleId()).isEqualTo(10L);
        assertThat(found.getVenueSeatId()).isEqualTo(1L);
        assertThat(found.getVenueSectionId()).isEqualTo(100L);
        assertThat(found.getGrade()).isEqualTo("VIP");
        assertThat(found.getPrice()).isEqualTo(170_000L);
        assertThat(found.getStatus()).isEqualTo(ScheduleSeatStatus.AVAILABLE);
        assertThat(found.getHoldId()).isNull();
        assertThat(found.getOrderId()).isNull();
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("같은 회차의 같은 물리 좌석은 두 번 저장할 수 없다")
    void saveDuplicate() {
        // given
        repository.save(ScheduleSeat.create(10L, 1L, 100L, "VIP", 170_000L));
        ScheduleSeat duplicate = ScheduleSeat.create(10L, 1L, 100L, "VIP", 170_000L);

        // when & then
        assertThatThrownBy(() -> repository.save(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("다른 회차의 같은 물리 좌석은 저장할 수 있다")
    void saveSameVenueSeatInOtherSchedule() {
        // given
        repository.save(ScheduleSeat.create(10L, 1L, 100L, "VIP", 170_000L));

        // when
        ScheduleSeat other = repository.save(ScheduleSeat.create(11L, 1L, 100L, "VIP", 170_000L));

        // then
        assertThat(other.getId()).isNotNull();
    }

    @Test
    @DisplayName("등급은 30자까지 저장된다")
    void saveGradeOfMaxLength() {
        // given: 길이 기준이 바이트가 아니라 글자 수인지 보려고 한글로 채운다
        String grade = "가".repeat(30);

        // when
        Long id = repository.save(ScheduleSeat.create(10L, 1L, 100L, grade, 170_000L)).getId();
        em.flush();
        em.clear();

        // then
        assertThat(repository.findById(id).orElseThrow().getGrade()).isEqualTo(grade);
    }

    @Test
    @DisplayName("등급이 31자이면 DB가 거절한다")
    void saveGradeOverMaxLength() {
        // given
        ScheduleSeat seat = ScheduleSeat.create(10L, 1L, 100L, "가".repeat(31), 170_000L);

        // when & then
        assertThatThrownBy(() -> repository.save(seat))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
