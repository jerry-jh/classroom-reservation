package com.example.newcomin.dto;

import com.example.newcomin.entity.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

// 회원 수정 요청. 비밀번호는 여기서 바꾸지 않는다. 역할(userRole)은 관리자만 바꿀 수 있다.
public record UserUpdateRequest(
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
