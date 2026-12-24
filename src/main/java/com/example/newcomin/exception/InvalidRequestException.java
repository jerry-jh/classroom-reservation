package com.example.newcomin.exception;

// 요청 값이 규칙에 맞지 않을 때 던진다. (HTTP 400)
// IllegalArgumentException은 라이브러리도 던지므로, 우리가 일부러 던진 것만 400이 되게 따로 만들었다.
public class InvalidRequestException extends IllegalArgumentException {
    public InvalidRequestException(String message) {
        super(message);
    }
}
