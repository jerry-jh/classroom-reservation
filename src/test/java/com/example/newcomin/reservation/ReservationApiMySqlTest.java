package com.example.newcomin.reservation;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

// ReservationApiTest를 실제 MySQL에서 돌리고, 컨트롤러를 거친 동시 요청도 확인한다.
// 컨트롤러의 사용자·강의실 조회가 예약 트랜잭션 안으로 들어가면 중복 예약이 생길 수 있다.
@ActiveProfiles("mysql")
class ReservationApiMySqlTest extends ReservationApiTest {

    @Test
    void HTTP로_동시에_20건을_보내도_1건만_성공한다() throws Exception {
        int threads = 20;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return reserve(validRequest()).andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> f : futures) statuses.add(f.get(30, TimeUnit.SECONDS));
            assertThat(statuses).filteredOn(s -> s == 201).hasSize(1);
            assertThat(statuses).filteredOn(s -> s == 409).hasSize(threads - 1);
        } finally {
            pool.shutdownNow();
        }
        assertThat(reservationRepository.count()).isEqualTo(1);
    }
}
