package com.example.newcomin.dto;

import com.example.newcomin.entity.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

// 회원 등록·수정 요청 (필수값이 같다). userId 칸이 없어서 등록으로 기존 회원을 덮어쓸 수 없다.
public record UserRequest(
        @NotBlank(message = "이메일은 필수입니다.") @Email(message = "이메일 형식이 아닙니다.") String userEmail,
        @NotBlank(message = "이름은 필수입니다.") String userName,
        @NotBlank(message = "역할은 필수입니다.") String userRole) {

    public User toEntity() {
        User user = new User();
        user.setUserEmail(userEmail);
        user.setUserName(userName);
        user.setUserRole(userRole);
        return user;
    }
}
