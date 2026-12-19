package com.example.newcomin.repository;

import com.example.newcomin.entity.Reservation;
import com.example.newcomin.entity.Room;
import com.example.newcomin.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {
    List<Reservation> findByUserId(User user);
    List<Reservation> findByRoomId(Room room);

    // 시간대 겹침: 기존 시작 < 새 종료 AND 기존 종료 > 새 시작
    // 끝나는 시각에 바로 시작하는 예약(10:00~11:00 뒤 11:00~12:00)은 겹침이 아니다.
    @Query("select count(r) > 0 from Reservation r " +
            "where r.roomId.roomId = :roomId and r.startTime < :endTime and r.endTime > :startTime")
    boolean existsOverlapping(@Param("roomId") Long roomId,
                              @Param("startTime") LocalDateTime startTime,
                              @Param("endTime") LocalDateTime endTime);
}
