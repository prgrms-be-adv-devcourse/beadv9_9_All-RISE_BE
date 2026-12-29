package com.zari.user.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

// 판매자를 만드는 기능(승인)이 아직 없어서 SQL로 직접 넣고, 끝날 때마다 테이블을 비운다
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SellerQueryApiTest {

    // 1부터 붙는 판매자 ID와 겹치지 않는 값을 써서, 두 ID를 바꿔 돌려주면 테스트가 실패하게 한다
    private static final Long USER_ID = 100L;
    private static final Long OTHER_USER_ID = 200L;

    @Autowired private SellerQueryApi sellerQueryApi;
    @Autowired private JdbcTemplate jdbcTemplate;

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("DELETE FROM sellers");
    }

    @Test
    @DisplayName("판매자인 회원을 조회하면 그 회원의 판매자 ID와 상태가 나온다")
    void findSeller() {
        // given
        insertSeller(OTHER_USER_ID, SellerStatus.ACTIVE);
        Long sellerId = insertSeller(USER_ID, SellerStatus.ACTIVE);

        // when
        Optional<SellerInfo> seller = sellerQueryApi.findByUserId(USER_ID);

        // then
        assertThat(seller).contains(new SellerInfo(sellerId, SellerStatus.ACTIVE));
    }

    @Test
    @DisplayName("정지된 판매자도 빠지지 않고 정지 상태로 나온다")
    void findSuspendedSeller() {
        // given
        Long sellerId = insertSeller(USER_ID, SellerStatus.SUSPENDED);

        // when
        Optional<SellerInfo> seller = sellerQueryApi.findByUserId(USER_ID);

        // then
        assertThat(seller).contains(new SellerInfo(sellerId, SellerStatus.SUSPENDED));
    }

    @Test
    @DisplayName("판매자가 아닌 회원을 조회하면 비어 있다")
    void findNonSeller() {
        // given
        insertSeller(OTHER_USER_ID, SellerStatus.ACTIVE);

        // when
        Optional<SellerInfo> seller = sellerQueryApi.findByUserId(USER_ID);

        // then
        assertThat(seller).isEmpty();
    }

    @Test
    @DisplayName("한 회원을 판매자로 두 번 저장할 수 없다")
    void insertDuplicate() {
        // given
        insertSeller(USER_ID, SellerStatus.ACTIVE);

        // when, then
        assertThatThrownBy(() -> insertSeller(USER_ID, SellerStatus.ACTIVE))
                .isInstanceOf(DuplicateKeyException.class);
    }

    private Long insertSeller(Long userId, SellerStatus status) {
        return jdbcTemplate.queryForObject(
                """
                INSERT INTO sellers (user_id, status, created_at, updated_at)
                VALUES (?, ?, now(), now())
                RETURNING id
                """,
                Long.class,
                userId,
                status.name());
    }
}
