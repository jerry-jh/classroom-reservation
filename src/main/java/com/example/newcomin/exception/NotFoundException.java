package com.example.newcomin.exception;

// 요청한 데이터(사용자, 강의실 등)가 없을 때 던진다. (HTTP 404)
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
