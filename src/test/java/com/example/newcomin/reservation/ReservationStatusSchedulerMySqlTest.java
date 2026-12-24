package com.example.newcomin.reservation;

import com.example.newcomin.entity.Reservation;
import com.example.newcomin.entity.ReservationStatus;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// ReservationStatusSchedulerTest를 실제 MySQL에서 돌리고, 예약 1000건에서 개선 전후를 잰다.
@ActiveProfiles("mysql")
class ReservationStatusSchedulerMySqlTest extends ReservationStatusSchedulerTest {

    static final int RESERVATIONS = 1000;
    static final int ROUNDS = 7;

    // 개선 전 코드를 그대로 옮긴 것. 비교용으로만 쓴다.
    void oldUpdate() {
        List<Reservation> reservations = reservationRepository.findAll();
        LocalDateTime now = LocalDateTime.now();
        for (Reservation reservation : reservations) {
            if (now.isAfter(reservation.getStartTime()) && now.isBefore(reservation.getEndTime())) {
                reservation.setReservationStatus(ReservationStatus.IN_USE);
            } else if (now.isBefore(reservation.getStartTime())) {
                reservation.setReservationStatus(ReservationStatus.RESERVED);
            } else if (now.isAfter(reservation.getEndTime())) {
                reservation.setReservationStatus(ReservationStatus.AVAILABLE);
            }
        }
        reservationRepository.saveAll(reservations);
    }

    @Test
    void 예약_1000건에서_전후_비교() {
        // 바꿀 것이 없는 평소의 1분과, 1000건이 모두 바뀌는 최악의 1분
        for (boolean allChange : new boolean[]{false, true}) {
            String label = allChange ? "1000건 모두 바뀜" : "바뀔 것 없음";
            int before = measure("개선 전, " + label, allChange, this::oldUpdate);
            int after = measure("개선 후, " + label, allChange, reservationService::updateReservationStatus);
            assertThat(after).isLessThan(before).isLessThanOrEqualTo(3);
        }
    }

    // 시간은 컴퓨터마다 달라서 출력만 하고, 통과 여부는 SQL 수로만 정한다.
    int measure(String label, boolean allChange, Runnable update) {
        List<Long> millis = new ArrayList<>();
        int sql = 0;
        for (int round = 0; round < ROUNDS; round++) {
            prepare(allChange);
            long start = System.nanoTime();
            sql = SqlSpy.count(update);
            millis.add((System.nanoTime() - start) / 1_000_000);
        }
        List<Long> sorted = millis.stream().sorted().toList();
        System.out.printf("[측정] %s: SQL %d개, 중앙값 %dms (%d회: %s)%n",
                label, sql, sorted.get(ROUNDS / 2), ROUNDS, millis);
        return sql;
    }

    // 지난 예약, 사용 중, 앞으로의 예약을 1/3씩 만든다.
    void prepare(boolean allChange) {
        reservationRepository.deleteAll();
        List<Reservation> list = new ArrayList<>();
        for (int i = 0; i < RESERVATIONS; i++) {
            ReservationStatus right = ReservationStatus.values()[i % 3];
            int start = right == ReservationStatus.RESERVED ? 1 : right == ReservationStatus.IN_USE ? -1 : -2;
            int end = right == ReservationStatus.RESERVED ? 2 : right == ReservationStatus.IN_USE ? 1 : -1;
            list.add(reservation(allChange ? null : right, start, end));
        }
        reservationRepository.saveAll(list);
    }
}
