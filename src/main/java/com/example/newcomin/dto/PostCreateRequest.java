package com.example.newcomin.dto;

import jakarta.validation.constraints.*;

// 건의사항 등록 요청. 작성자는 로그인한 사람, 작성 시각은 서버 시각이다.
public record PostCreateRequest(
        @NotBlank(message = "제목은 필수입니다.") String postTitle,
        @NotBlank(message = "내용은 필수입니다.") String postContent) {
}
