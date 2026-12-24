package com.example.newcomin.dto;

import jakarta.validation.constraints.NotNull;

// 요청 JSON의 {"facilityId": 1} 부분
public record FacilityIdRequest(@NotNull(message = "시설 ID는 필수입니다.") Long facilityId) {
}
