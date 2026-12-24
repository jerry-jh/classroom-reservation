package com.example.newcomin.security;

import com.example.newcomin.entity.User;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.AuthorityUtils;

// 세션에 저장되는 로그인한 사람. 컨트롤러에서 @AuthenticationPrincipal로 받는다.
public class LoginUser extends org.springframework.security.core.userdetails.User {

    private final Long userId;
    private final boolean admin;

    public LoginUser(User user, boolean admin) {
        // 로그인 기능이 생기기 전에 만든 회원은 비밀번호가 없다. 빈 값은 어떤 비밀번호와도 일치하지 않는다.
        super(user.getUserEmail(), user.getPassword() == null ? "" : user.getPassword(),
                admin ? AuthorityUtils.createAuthorityList("ROLE_ADMIN") : AuthorityUtils.NO_AUTHORITIES);
        this.userId = user.getUserId();
        this.admin = admin;
    }

    public Long getUserId() {
        return userId;
    }

    public boolean isAdmin() {
        return admin;
    }

    // 본인이나 관리자가 아니면 403
    public void requireSelfOrAdmin(Long ownerId) {
        if (!admin && !userId.equals(ownerId)) {
            throw new AccessDeniedException("본인이나 관리자만 할 수 있습니다.");
        }
    }

    public void requireSelfOrAdmin(User owner) {
        requireSelfOrAdmin(owner == null ? null : owner.getUserId());
    }
}
