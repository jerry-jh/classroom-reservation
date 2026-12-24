package com.example.newcomin.dto;

import com.example.newcomin.entity.Admin;

public record AdminResponse(Long adminId, UserResponse userId) {

    public static AdminResponse from(Admin admin) {
        if (admin == null) return null;
        return new AdminResponse(admin.getAdminId(), UserResponse.from(admin.getUserId()));
    }
}
