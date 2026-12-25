package com.example.newcomin.dto;

import com.example.newcomin.entity.User;

// 로그인한 내 정보. admin은 화면에서 관리 메뉴를 보여 줄지 정할 때만 쓴다. 실제 권한은 서버가 요청마다 검사한다.
public record MeResponse(Long userId, String userEmail, String userName, String userRole, boolean admin) {

    public static MeResponse from(User user, boolean admin) {
        return new MeResponse(user.getUserId(), user.getUserEmail(), user.getUserName(), user.getUserRole(), admin);
    }
}
