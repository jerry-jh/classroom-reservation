package com.example.newcomin.dto;

import jakarta.validation.constraints.NotNull;

// 요청 JSON의 {"userId": 1} 부분
public record UserIdRequest(@NotNull(message = "사용자 ID는 필수입니다.") Long userId) {
}
