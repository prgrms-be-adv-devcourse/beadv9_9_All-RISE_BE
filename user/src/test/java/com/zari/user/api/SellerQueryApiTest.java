package com.zari.user.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zari.TestcontainersConfiguration;
import com.zari.user.api.dto.SellerInfo;
import com.zari.user.api.dto.SellerStatus;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

// 판매자 승인 기능이 아직 없어서 SQL로 직접 저장
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SellerQueryApiTest {

    // 판매자 ID(1부터 증가)와 겹치지 않는 값
    private static final Long USER_ID = 100L;
    private static final Long OTHER_USER_ID = 200L;

    @Autowired private SellerQueryApi sellerQueryApi;
    @Autowired private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        insertUser(USER_ID);
        insertUser(OTHER_USER_ID);
    }

    @AfterEach
    void tearDown() {
        // 외래키가 있어서 sellers부터 삭제
        jdbcTemplate.update("DELETE FROM sellers");
        jdbcTemplate.update("DELETE FROM users");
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

    @Test
    @DisplayName("users에 없는 회원은 판매자로 저장할 수 없다")
    void insertWithoutUser() {
        // given
        Long unknownUserId = 300L;

        // when, then
        assertThatThrownBy(() -> insertSeller(unknownUserId, SellerStatus.ACTIVE))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_sellers_user_id");
    }

    private void insertUser(Long id) {
        jdbcTemplate.update(
                """
                INSERT INTO users (id, email, password, name, phone, role, status, terms_version,
                    terms_agreed_at, age_confirmed_at, created_at, updated_at)
                VALUES (?, ?, 'encoded-password', '홍길동', ?, 'BUYER', 'ACTIVE', 'v1.0',
                    now(), now(), now(), now())
                """,
                id,
                "user%d@example.com".formatted(id),
                "010%08d".formatted(id));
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
