package com.example.newcomin.security;

import com.example.newcomin.entity.Admin;
import com.example.newcomin.entity.User;
import com.example.newcomin.repository.AdminRepository;
import com.example.newcomin.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// 관리자 등록은 관리자만 할 수 있으므로, 첫 관리자는 서버가 켜질 때 환경변수로 만든다.
@Component
public class AdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);

    private final UserRepository userRepository;
    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public AdminInitializer(UserRepository userRepository, AdminRepository adminRepository,
                            PasswordEncoder passwordEncoder,
                            @Value("${ADMIN_EMAIL:}") String email, @Value("${ADMIN_PASSWORD:}") String password) {
        this.userRepository = userRepository;
        this.adminRepository = adminRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank()) return;

        User existing = userRepository.findByUserEmail(email).orElse(null);
        if (existing != null) {
            // 누군가 이 이메일로 먼저 가입했을 수 있으므로, 이미 있는 회원을 관리자로 올리지 않는다.
            if (!adminRepository.existsByUserId(existing)) {
                log.warn("ADMIN_EMAIL로 이미 가입한 일반 회원이 있어 관리자를 만들지 않았습니다.");
            }
            return;
        }
        User user = new User();
        user.setUserEmail(email);
        user.setUserName("관리자");
        user.setUserRole("STAFF");
        user.setPassword(passwordEncoder.encode(password));
        Admin admin = new Admin();
        admin.setUserId(userRepository.save(user));
        adminRepository.save(admin);
        log.info("첫 관리자를 만들었습니다.");
    }
}
