package com.example.newcomin.dto;

import jakarta.validation.constraints.NotNull;

// 요청 JSON의 {"roomId": 1} 부분
public record RoomIdRequest(@NotNull(message = "강의실 ID는 필수입니다.") Long roomId) {
}
