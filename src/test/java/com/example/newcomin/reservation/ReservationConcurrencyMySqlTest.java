package com.example.newcomin.reservation;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

// ReservationConcurrencyTest의 테스트를 그대로 물려받아 H2 대신 실제 MySQL에서 돌린다.
@ActiveProfiles("mysql")
class ReservationConcurrencyMySqlTest extends ReservationConcurrencyTest {

    @Autowired JdbcTemplate jdbcTemplate;

    // 설정 실수로 H2에서 돌면서 통과한 것처럼 보이는 일을 막는다.
    @Test
    void 실제_MySQL의_REPEATABLE_READ에서_돌고_있다() {
        assertThat(jdbcTemplate.queryForObject("select version()", String.class)).startsWith("8.4");
        assertThat(jdbcTemplate.queryForObject("select @@transaction_isolation", String.class))
                .isEqualTo("REPEATABLE-READ");
    }
}
