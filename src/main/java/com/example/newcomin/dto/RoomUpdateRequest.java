package com.example.newcomin.dto;

import jakarta.validation.constraints.*;

// 강의실 수정 요청. 이름과 수용 인원만 바꾸므로 시설과 관리자는 받지 않는다.
public record RoomUpdateRequest(
        @NotBlank(message = "강의실 이름은 필수입니다.") String roomName,
        @NotNull(message = "수용 인원은 필수입니다.") @Min(value = 1, message = "수용 인원은 1명 이상이어야 합니다.") Integer roomCapacity) {
}
