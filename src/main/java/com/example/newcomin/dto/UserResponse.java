package com.example.newcomin.dto;

import com.example.newcomin.entity.User;

public record UserResponse(Long userId, String userEmail, String userName, String userRole) {

    public static UserResponse from(User user) {
        if (user == null) return null;
        return new UserResponse(user.getUserId(), user.getUserEmail(), user.getUserName(), user.getUserRole());
    }
}
