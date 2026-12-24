package com.example.newcomin.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// 회원가입 요청. 역할(userRole) 칸이 없어서 가입하면서 역할을 고를 수 없다.
public record UserCreateRequest(
        @NotBlank(message = "이메일은 필수입니다.") @Email(message = "이메일 형식이 아닙니다.") String userEmail,
        @NotBlank(message = "이름은 필수입니다.") String userName,
        // BCrypt는 72바이트까지만 쓰므로 상한을 둔다.
        @NotNull(message = "비밀번호는 필수입니다.")
        @Size(min = 8, max = 64, message = "비밀번호는 8자 이상 64자 이하여야 합니다.") String password) {
}
