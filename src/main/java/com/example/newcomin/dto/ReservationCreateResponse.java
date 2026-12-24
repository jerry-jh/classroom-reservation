package com.example.newcomin.dto;

import com.example.newcomin.entity.Reservation;
import com.example.newcomin.entity.ReservationStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// 예약 등록 응답. 시각이 "2030-03-05T10:00:00" 모양으로 나간다.
public record ReservationCreateResponse(Long reservationId, ReservationStatus reservationStatus,
                                        LocalDateTime startTime, LocalDateTime endTime, LocalDate reservationDate,
                                        List<Long> companions, RoomResponse roomId, UserResponse userId) {

    public static ReservationCreateResponse from(Reservation r) {
        return new ReservationCreateResponse(r.getReservationId(), r.getReservationStatus(),
                r.getStartTime(), r.getEndTime(), r.getReservationDate(),
                r.getCompanions(), RoomResponse.from(r.getRoomId()), UserResponse.from(r.getUserId()));
    }
}
