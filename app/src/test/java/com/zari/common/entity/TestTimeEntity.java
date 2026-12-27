package com.zari.common.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** BaseTimeEntity 검증용. 테스트에서만 쓴다. */
@Entity
@Table(name = "test_time_entities")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class TestTimeEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    TestTimeEntity(String name) {
        this.name = name;
    }

    void rename(String name) {
        this.name = name;
    }
}
