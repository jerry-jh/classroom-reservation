package com.example.newcomin.reservation;

import com.example.newcomin.entity.*;
import com.example.newcomin.repository.ReservationRepository;
import com.example.newcomin.repository.RoomRepository;
import com.example.newcomin.repository.UserRepository;
import com.example.newcomin.service.ReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

// 실험: 트랜잭션 A 안에서 "강의실 잠금"보다 먼저 일반 SELECT를 하면 어떻게 되는가?
// 순서를 고정해서 매번 같은 결과가 나오게 한다.
//   A: 트랜잭션 시작 (→ 경우에 따라 일반 SELECT)
//   B: 같은 시간대 예약을 저장하고 커밋
//   A: 강의실 잠금 → 겹침 검사
@SpringBootTest
@ActiveProfiles("mysql")
class LockOrderMySqlTest {

    @Autowired ReservationService reservationService;
    @Autowired ReservationRepository reservationRepository;
    @Autowired RoomRepository roomRepository;
    @Autowired UserRepository userRepository;
    @Autowired PlatformTransactionManager txManager;

    User user;
    Room room;
    static final LocalDate DAY = LocalDate.of(2030, 3, 4);

    @BeforeEach
    void setUp() {
        reservationRepository.deleteAll();
        roomRepository.deleteAll();
        userRepository.deleteAll();
        user = userRepository.save(TestData.user("lockorder"));
        room = roomRepository.save(TestData.room("301호"));
    }

    // A의 겹침 검사가 B의 예약을 발견했는지 돌려준다.
    boolean aFindsReservationOfB(int isolation, boolean selectBeforeLock) {
        TransactionTemplate a = new TransactionTemplate(txManager);
        a.setIsolationLevel(isolation);
        return Boolean.TRUE.equals(a.execute(status -> {
            if (selectBeforeLock) userRepository.findById(user.getUserId());
            reserveInAnotherTransaction();
            roomRepository.findByIdForUpdate(room.getRoomId()).orElseThrow();
            return reservationRepository.existsOverlapping(room.getRoomId(), DAY.atTime(10, 0), DAY.atTime(11, 0));
        }));
    }

    // 다른 스레드 = 다른 커넥션 = 다른 트랜잭션. 커밋까지 기다린다.
    void reserveInAnotherTransaction() {
        CompletableFuture.runAsync(() -> reservationService.createReservation(
                user, List.of(), room, ReservationStatus.RESERVED,
                DAY.atTime(10, 0), DAY.atTime(11, 0), DAY)).orTimeout(20, TimeUnit.SECONDS).join();
    }

    @Test
    void 잠금이_첫_쿼리면_먼저_커밋된_예약을_발견한다() {
        assertThat(aFindsReservationOfB(TransactionDefinition.ISOLATION_REPEATABLE_READ, false)).isTrue();
    }

    @Test
    void 잠금보다_먼저_일반_SELECT를_하면_먼저_커밋된_예약을_놓친다() {
        assertThat(aFindsReservationOfB(TransactionDefinition.ISOLATION_REPEATABLE_READ, true)).isFalse();
    }

    @Test
    void READ_COMMITTED에서는_먼저_일반_SELECT를_해도_발견한다() {
        assertThat(aFindsReservationOfB(TransactionDefinition.ISOLATION_READ_COMMITTED, true)).isTrue();
    }
}
