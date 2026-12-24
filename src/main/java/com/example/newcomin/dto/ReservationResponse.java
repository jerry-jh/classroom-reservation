package com.example.newcomin.dto;

import com.example.newcomin.entity.Reservation;
import com.example.newcomin.entity.ReservationStatus;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

// 예약 조회 응답. 시각이 "10:00" 모양으로 나간다.
public record ReservationResponse(Long reservationId, ReservationStatus reservationStatus, LocalDate reservationDate,
                                  String startTime, String endTime,
                                  List<Long> companions, RoomResponse roomId, UserResponse userId) {

    private static final DateTimeFormatter HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm");

    public static ReservationResponse from(Reservation r) {
        return new ReservationResponse(r.getReservationId(), r.getReservationStatus(), r.getReservationDate(),
                r.getStartTime().format(HOUR_MINUTE), r.getEndTime().format(HOUR_MINUTE),
                r.getCompanions(), RoomResponse.from(r.getRoomId()), UserResponse.from(r.getUserId()));
    }
}
