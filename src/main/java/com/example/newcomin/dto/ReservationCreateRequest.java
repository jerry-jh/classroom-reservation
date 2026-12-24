package com.example.newcomin.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// 예약 등록 요청. userId와 roomId는 {"userId": {"userId": 1}}처럼 한 겹 더 들어 있다.
// @NotNull은 바깥 값이 있는지, @Valid는 그 안쪽 규칙까지 검사한다.
public record ReservationCreateRequest(
        @NotNull(message = "사용자는 필수입니다.") @Valid UserIdRequest userId,
        @NotNull(message = "강의실은 필수입니다.") @Valid RoomIdRequest roomId,
        List<@NotNull(message = "동반자 ID는 비어 있을 수 없습니다.") Long> companions,
        @NotNull(message = "시작 시각은 필수입니다.") LocalDateTime startTime,
        @NotNull(message = "종료 시각은 필수입니다.") LocalDateTime endTime,
        @NotNull(message = "예약 날짜는 필수입니다.") LocalDate reservationDate) {

    // 동반자는 선택 항목이다. 안 보내면 빈 목록으로 본다.
    public ReservationCreateRequest {
        if (companions == null) companions = List.of();
    }
}
