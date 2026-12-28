package com.zari.common.entity;

import static org.assertj.core.api.Assertions.assertThat;

import com.zari.TestcontainersConfiguration;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class JpaAuditingAutoApplyTest {

    @Autowired private EntityManager em;
    @Autowired private TransactionTemplate tx;

    @Test
    @DisplayName("앱 전체를 띄우면 따로 설정하지 않아도 시각이 들어간다")
    void autoApplied() {
        // when
        TestTimeEntity saved =
                tx.execute(status -> {
                    TestTimeEntity entity = new TestTimeEntity("처음");
                    em.persist(entity);
                    return entity;
                });

        // then
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
    }
}
