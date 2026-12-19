package com.example.newcomin.reservation;

import com.example.newcomin.entity.*;
import com.example.newcomin.exception.ReservationConflictException;
import com.example.newcomin.repository.ReservationRepository;
import com.example.newcomin.repository.RoomRepository;
import com.example.newcomin.repository.UserRepository;
import com.example.newcomin.service.ReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

// 동시에 들어온 요청이 "확인 → 저장" 사이에 끼어들어 중복 예약이 생기지 않는지 검증한다.
@SpringBootTest
class ReservationConcurrencyTest {

    @Autowired ReservationService reservationService;
    @Autowired ReservationRepository reservationRepository;
    @Autowired RoomRepository roomRepository;
    @Autowired UserRepository userRepository;

    User user;
    Room room;
    static final LocalDate DAY = LocalDate.of(2030, 3, 3);
    static final int THREADS = 20;

    @BeforeEach
    void setUp() {
        reservationRepository.deleteAll();
        roomRepository.deleteAll();
        userRepository.deleteAll();
        user = userRepository.save(TestData.user("concurrency"));
        room = roomRepository.save(TestData.room("201호"));
    }

    // 모든 스레드를 동시에 출발시키고 결과를 센다.
    int[] runConcurrently(List<int[]> slots) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(slots.size());
        CountDownLatch ready = new CountDownLatch(slots.size());
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger ok = new AtomicInteger(), conflict = new AtomicInteger(), other = new AtomicInteger();
        List<Future<?>> futures = new java.util.ArrayList<>();
        for (int[] s : slots) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    reservationService.createReservation(user, List.of(), room, ReservationStatus.RESERVED,
                            DAY.atTime(s[0], 0), DAY.atTime(s[1], 0), DAY);
                    ok.incrementAndGet();
                } catch (ReservationConflictException e) {
                    conflict.incrementAndGet();
                } catch (Exception e) {
                    other.incrementAndGet();
                }
                return null;
            }));
        }
        ready.await();
        start.countDown();
        for (Future<?> f : futures) f.get(30, TimeUnit.SECONDS);
        pool.shutdown();
        return new int[]{ok.get(), conflict.get(), other.get()};
    }

    @RepeatedTest(3)
    void 같은_강의실_같은_시간에_동시_20건이면_1건만_성공한다() throws Exception {
        List<int[]> slots = java.util.Collections.nCopies(THREADS, new int[]{10, 11});
        int[] r = runConcurrently(slots);
        assertThat(r[0]).isEqualTo(1);
        assertThat(r[1]).isEqualTo(THREADS - 1);
        assertThat(r[2]).isZero();
        assertThat(reservationRepository.findByRoomId(room)).hasSize(1);
    }

    @Test
    void 서로_겹치지_않는_시간대_동시_요청은_모두_성공한다() throws Exception {
        List<int[]> slots = new java.util.ArrayList<>();
        for (int h = 0; h < 12; h++) slots.add(new int[]{h, h + 1}); // 0~1시, 1~2시, ... 11~12시
        int[] r = runConcurrently(slots);
        assertThat(r[0]).isEqualTo(12);
        assertThat(r[1] + r[2]).isZero();
        assertThat(reservationRepository.findByRoomId(room)).hasSize(12);
    }

    @Test
    void 일부가_겹치는_동시_요청에서도_저장된_예약끼리는_겹치지_않는다() throws Exception {
        List<int[]> slots = new java.util.ArrayList<>();
        for (int i = 0; i < THREADS; i++) { int h = i % 6; slots.add(new int[]{h, h + 2}); } // 2시간짜리가 서로 걸침
        int[] r = runConcurrently(slots);
        assertThat(r[2]).isZero();
        List<Reservation> saved = reservationRepository.findByRoomId(room);
        assertThat(saved).hasSize(r[0]);
        for (int i = 0; i < saved.size(); i++)
            for (int j = i + 1; j < saved.size(); j++) {
                Reservation a = saved.get(i), b = saved.get(j);
                boolean overlap = a.getStartTime().isBefore(b.getEndTime()) && a.getEndTime().isAfter(b.getStartTime());
                assertThat(overlap).as("겹치는 예약이 저장됨: %s / %s", a.getReservationId(), b.getReservationId()).isFalse();
            }
    }
}
