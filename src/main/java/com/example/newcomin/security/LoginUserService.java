package com.example.newcomin.security;

import com.example.newcomin.entity.User;
import com.example.newcomin.repository.AdminRepository;
import com.example.newcomin.repository.UserRepository;
import lombok.AllArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

// 로그인할 때 Spring Security가 이메일로 회원을 찾는 곳
@Service
@AllArgsConstructor
public class LoginUserService implements UserDetailsService {

    private final UserRepository userRepository;
    private final AdminRepository adminRepository;

    @Override
    public UserDetails loadUserByUsername(String userEmail) {
        User user = userRepository.findByUserEmail(userEmail)
                .orElseThrow(() -> new UsernameNotFoundException(userEmail));
        // 관리자인지는 admins 테이블로만 정한다. userRole은 학생/교직원 같은 표시일 뿐 권한이 아니다.
        return new LoginUser(user, adminRepository.existsByUserId(user));
    }
}
