package com.zari.user;

import com.zari.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** user 모듈 단독으로 PostgreSQL과 함께 뜨는지 확인한다. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class UserModuleContextTest {

    @Test
    void contextLoads() {}
}
