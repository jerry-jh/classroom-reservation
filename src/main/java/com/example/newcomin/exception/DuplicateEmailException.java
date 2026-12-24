package com.example.newcomin.exception;

// 이미 가입한 이메일일 때 던진다. (HTTP 409)
public class DuplicateEmailException extends RuntimeException {
    public DuplicateEmailException() {
        super("이미 가입한 이메일입니다.");
    }
}
