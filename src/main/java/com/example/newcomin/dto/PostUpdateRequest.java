package com.example.newcomin.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDateTime;

// 건의사항 수정 요청. 작성자는 바꾸지 않는다.
public record PostUpdateRequest(
        @NotBlank(message = "제목은 필수입니다.") String postTitle,
        @NotBlank(message = "내용은 필수입니다.") String postContent,
        @NotNull(message = "작성 시각은 필수입니다.") LocalDateTime postDate) {
}
