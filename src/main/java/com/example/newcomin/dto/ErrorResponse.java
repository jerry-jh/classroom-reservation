package com.example.newcomin.dto;

// 모든 API의 오류 응답 모양: {"status": 404, "message": "존재하지 않는 강의실입니다."}
public record ErrorResponse(int status, String message) {
}
