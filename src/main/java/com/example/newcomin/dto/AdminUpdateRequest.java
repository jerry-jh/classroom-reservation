package com.example.newcomin.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

// 관리자 수정 요청: {"userId": {"userId": 1}}
// 등록 요청은 {"userId": 1}이라 모양이 달라서 UserIdRequest를 쓴다.
public record AdminUpdateRequest(@NotNull(message = "사용자는 필수입니다.") @Valid UserIdRequest userId) {
}
