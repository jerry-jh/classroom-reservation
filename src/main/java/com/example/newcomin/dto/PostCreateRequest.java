package com.example.newcomin.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

// 건의사항 등록 요청. 작성 시각은 서버가 정한다.
public record PostCreateRequest(
        @NotNull(message = "작성자는 필수입니다.") @Valid UserIdRequest userId,
        @NotBlank(message = "제목은 필수입니다.") String postTitle,
        @NotBlank(message = "내용은 필수입니다.") String postContent) {
}
