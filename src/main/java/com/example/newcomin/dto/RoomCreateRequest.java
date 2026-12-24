package com.example.newcomin.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

// 강의실 등록 요청. 관리자는 선택 항목이지만, 보낸다면 안쪽 ID가 있어야 한다.
public record RoomCreateRequest(
        @NotBlank(message = "강의실 이름은 필수입니다.") String roomName,
        @NotNull(message = "수용 인원은 필수입니다.") @Min(value = 1, message = "수용 인원은 1명 이상이어야 합니다.") Integer roomCapacity,
        @NotNull(message = "시설은 필수입니다.") @Valid FacilityIdRequest facilityId,
        @Valid AdminIdRequest adminId) {
}
