package com.example.newcomin.reservation;

import com.example.newcomin.entity.*;
import com.example.newcomin.exception.ReservationConflictException;
import com.example.newcomin.repository.ReservationRepository;
import com.example.newcomin.repository.RoomRepository;
import com.example.newcomin.repository.UserRepository;
import com.example.newcomin.service.ReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class ReservationOverlapTest {

    @Autowired ReservationService reservationService;
    @Autowired ReservationRepository reservationRepository;
    @Autowired RoomRepository roomRepository;
    @Autowired UserRepository userRepository;

    User user;
    Room room1, room2;
    static final LocalDate DAY = LocalDate.of(2030, 3, 2);

    @BeforeEach
    void setUp() {
        reservationRepository.deleteAll();
        roomRepository.deleteAll();
        userRepository.deleteAll();
        user = userRepository.save(TestData.user("overlap"));
        room1 = roomRepository.save(TestData.room("101호"));
        room2 = roomRepository.save(TestData.room("102호"));
        reserve(room1, 10, 0, 11, 0); // 기존 예약 10:00~11:00
    }

    Reservation reserve(Room room, int sh, int sm, int eh, int em) {
        return reservationService.createReservation(user, List.of(), room, ReservationStatus.RESERVED,
                DAY.atTime(sh, sm), DAY.atTime(eh, em), DAY);
    }

    @Test
    void 일부만_겹쳐도_거부한다() {
        assertThatThrownBy(() -> reserve(room1, 10, 30, 11, 30)).isInstanceOf(ReservationConflictException.class);
        assertThatThrownBy(() -> reserve(room1, 9, 30, 10, 30)).isInstanceOf(ReservationConflictException.class);
    }

    @Test
    void 같은_시간이나_포함되는_시간은_거부한다() {
        assertThatThrownBy(() -> reserve(room1, 10, 0, 11, 0)).isInstanceOf(ReservationConflictException.class);
        assertThatThrownBy(() -> reserve(room1, 10, 15, 10, 45)).isInstanceOf(ReservationConflictException.class);
        assertThatThrownBy(() -> reserve(room1, 9, 0, 12, 0)).isInstanceOf(ReservationConflictException.class);
    }

    @Test
    void 끝나는_시각에_바로_시작하는_예약은_허용한다() {
        assertThatCode(() -> reserve(room1, 11, 0, 12, 0)).doesNotThrowAnyException();
        assertThatCode(() -> reserve(room1, 9, 0, 10, 0)).doesNotThrowAnyException();
    }

    @Test
    void 다른_강의실은_같은_시간이어도_허용한다() {
        assertThatCode(() -> reserve(room2, 10, 0, 11, 0)).doesNotThrowAnyException();
    }

    @Test
    void 시작이_종료보다_늦거나_같으면_거부한다() {
        assertThatThrownBy(() -> reserve(room1, 14, 0, 13, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> reserve(room1, 14, 0, 14, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 거부된_요청은_저장되지_않는다() {
        try { reserve(room1, 10, 30, 11, 30); } catch (ReservationConflictException ignored) { }
        assertThat(reservationRepository.findByRoomId(room1)).hasSize(1);
    }
}
