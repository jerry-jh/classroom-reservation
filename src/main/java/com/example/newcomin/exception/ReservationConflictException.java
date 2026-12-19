package com.example.newcomin.exception;

// 같은 강의실의 같은 시간대에 이미 예약이 있을 때 던진다. (HTTP 409)
public class ReservationConflictException extends RuntimeException {
    public ReservationConflictException(String message) {
        super(message);
    }
}
