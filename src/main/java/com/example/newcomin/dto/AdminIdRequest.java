package com.example.newcomin.dto;

import jakarta.validation.constraints.NotNull;

// 요청 JSON의 {"adminId": 1} 부분
public record AdminIdRequest(@NotNull(message = "관리자 ID는 필수입니다.") Long adminId) {
}
