package com.zari.common.entity;

import static org.assertj.core.api.Assertions.assertThat;

import com.zari.TestcontainersConfiguration;
import com.zari.common.config.JpaAuditingConfig;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

// @DataJpaTest는 설정 클래스를 읽지 않아서 JpaAuditingConfig를 직접 불러온다
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TestcontainersConfiguration.class, JpaAuditingConfig.class})
class BaseTimeEntityTest {

    @Autowired private TestEntityManager em;

    @Test
    @DisplayName("저장하면 생성 시각과 수정 시각이 들어간다")
    void save() {
        // given
        LocalDateTime before = LocalDateTime.now();

        // when
        TestTimeEntity saved = em.persistFlushFind(new TestTimeEntity("처음"));

        // then
        assertThat(saved.getCreatedAt()).isAfterOrEqualTo(before.minusSeconds(1));
        assertThat(saved.getUpdatedAt()).isAfterOrEqualTo(before.minusSeconds(1));
    }

    @Test
    @DisplayName("수정하면 수정 시각만 바뀌고 생성 시각은 그대로다")
    void update() {
        // given
        TestTimeEntity saved = em.persistFlushFind(new TestTimeEntity("처음"));
        LocalDateTime createdAt = saved.getCreatedAt();
        LocalDateTime updatedAt = saved.getUpdatedAt();

        // when
        saved.rename("바꿈");
        em.flush();
        em.clear();
        TestTimeEntity found = em.find(TestTimeEntity.class, saved.getId());

        // then
        assertThat(found.getName()).isEqualTo("바꿈");
        assertThat(found.getCreatedAt()).isEqualTo(createdAt);
        assertThat(found.getUpdatedAt()).isAfter(updatedAt);
    }

    @Test
    @DisplayName("생성 시각만 있는 엔티티도 저장하면 생성 시각이 들어간다")
    void saveCreatedOnly() {
        // when
        TestCreatedEntity saved = em.persistFlushFind(new TestCreatedEntity("처음"));

        // then
        assertThat(saved.getCreatedAt()).isNotNull();
    }
}
