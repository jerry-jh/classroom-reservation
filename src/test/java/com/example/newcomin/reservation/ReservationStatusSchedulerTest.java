package com.example.newcomin.reservation;

import com.example.newcomin.security.LoginUser;
import com.example.newcomin.entity.*;
import com.example.newcomin.repository.ReservationRepository;
import com.example.newcomin.repository.RoomRepository;
import com.example.newcomin.repository.UserRepository;
import com.example.newcomin.service.ReservationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

// 매분 도는 예약 상태 갱신이 상태를 맞게 바꾸는지, 그 사이 취소된 예약을 되살리지 않는지 확인한다.
@SpringBootTest(properties = "spring.jpa.properties.hibernate.session_factory.statement_inspector="
        + "com.example.newcomin.reservation.SqlSpy")
class ReservationStatusSchedulerTest {

    @Autowired ReservationService reservationService;
    @Autowired ReservationRepository reservationRepository;
    @Autowired RoomRepository roomRepository;
    @Autowired UserRepository userRepository;

    User user;
    Room room;

    @BeforeEach
    void setUp() {
        cleanUp();
        user = userRepository.save(TestData.user("scheduler"));
        room = roomRepository.save(TestData.room("501호"));
    }

    @AfterEach
    void cleanUp() {
        reservationRepository.deleteAll();
        roomRepository.deleteAll();
        userRepository.deleteAll();
    }

    // 지금부터 startHour시간 뒤에 시작해서 endHour시간 뒤에 끝나는 예약
    Reservation reservation(ReservationStatus status, int startHour, int endHour) {
        LocalDateTime now = LocalDateTime.now();
        Reservation r = new Reservation();
        r.setUserId(user);
        r.setRoomId(room);
        r.setCompanions(new ArrayList<>(List.of(user.getUserId())));
        r.setReservationStatus(status);
        r.setStartTime(now.plusHours(startHour));
        r.setEndTime(now.plusHours(endHour));
        r.setReservationDate(r.getStartTime().toLocalDate());
        return r;
    }

    @ParameterizedTest(name = "{0}시간 뒤 시작, {1}시간 뒤 끝, 지금 상태 {2} → {3}")
    @CsvSource(nullValues = "null", textBlock = """
             1,  2, RESERVED,  RESERVED
             1,  2, IN_USE,    RESERVED
             1,  2, null,      RESERVED
            -1,  1, RESERVED,  IN_USE
            -1,  1, AVAILABLE, IN_USE
            -1,  1, null,      IN_USE
            -2, -1, RESERVED,  AVAILABLE
            -2, -1, IN_USE,    AVAILABLE
            -2, -1, null,      AVAILABLE
            """)
    void 시간에_맞게_상태가_바뀐다(int start, int end, ReservationStatus before, ReservationStatus after) {
        Long id = reservationRepository.save(reservation(before, start, end)).getReservationId();
        reservationService.updateReservationStatus();
        assertThat(reservationRepository.findById(id).orElseThrow().getReservationStatus()).isEqualTo(after);
    }

    // 스케줄러가 첫 SQL을 보낸 뒤, 다음 SQL을 보내기 전에 사용자가 예약을 취소하는 상황을 매번 똑같이 만든다.
    @ParameterizedTest(name = "{0}시간 뒤 시작, {1}시간 뒤 끝")
    @CsvSource({"1, 2", "-1, 1", "-2, -1"})
    void 갱신_도중_취소된_예약이_되살아나지_않는다(int start, int end) {
        Long id = reservationRepository.save(reservation(null, start, end)).getReservationId();
        AtomicBoolean cancelled = new AtomicBoolean();

        SqlSpy.count(reservationService::updateReservationStatus, () -> {
            CompletableFuture.runAsync(() -> reservationService.deleteReservation(id, new LoginUser(user, false)))
                    .orTimeout(20, TimeUnit.SECONDS).join();
            cancelled.set(true);
        });

        assertThat(cancelled).as("취소가 정말 끼어들었는지").isTrue();
        assertThat(reservationRepository.count()).isZero();
    }

    @Test
    void 예약이_늘어도_SQL_수는_늘지_않는다() {
        reservationRepository.save(reservation(ReservationStatus.RESERVED, -1, 1));
        int one = SqlSpy.count(reservationService::updateReservationStatus);
        for (int i = 0; i < 30; i++) reservationRepository.save(reservation(ReservationStatus.RESERVED, -1, 1));
        int many = SqlSpy.count(reservationService::updateReservationStatus);
        assertThat(many).isEqualTo(one);
    }
}
