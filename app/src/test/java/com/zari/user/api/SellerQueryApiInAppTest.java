package com.zari.user.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.zari.TestcontainersConfiguration;
import com.zari.user.api.dto.SellerInfo;
import com.zari.user.api.dto.SellerStatus;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

// user 모듈은 runtimeOnly라서 실제로 주입되는지 확인
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SellerQueryApiInAppTest {

    @Autowired private SellerQueryApi sellerQueryApi;
    @Autowired private JdbcTemplate jdbcTemplate;

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("DELETE FROM sellers");
    }

    @Test
    @DisplayName("app의 다른 도메인도 판매자를 조회할 수 있다")
    void findSeller() {
        // given
        jdbcTemplate.update(
                """
                INSERT INTO sellers (user_id, status, created_at, updated_at)
                VALUES (1, 'ACTIVE', now(), now())
                """);

        // when
        Optional<SellerInfo> seller = sellerQueryApi.findByUserId(1L);

        // then
        assertThat(seller).map(SellerInfo::status).contains(SellerStatus.ACTIVE);
    }
}
