package com.example.newcomin.config;

import com.example.newcomin.dto.ErrorResponse;
import com.example.newcomin.dto.UserResponse;
import com.example.newcomin.repository.UserRepository;
import com.example.newcomin.security.LoginUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.actuate.autoconfigure.security.servlet.EndpointRequest;
import org.springframework.boot.web.servlet.server.CookieSameSiteSupplier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import java.io.IOException;

// 세션 로그인과 주소별 권한. "본인 것인지"는 데이터를 봐야 알 수 있어서 서비스에서 확인한다.
@Configuration
public class SecurityConfig {

    private final ObjectMapper objectMapper;
    private final UserRepository userRepository;

    public SecurityConfig(ObjectMapper objectMapper, UserRepository userRepository) {
        this.objectMapper = objectMapper;
        this.userRepository = userRepository;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(auth -> auth
                        // 서버 오류(500)가 로그인 오류(401)로 바뀌어 보이지 않게 한다.
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        // 상태 확인과 지표. docker-compose에서는 밖으로 열지 않는 포트로만 나간다.
                        .requestMatchers(EndpointRequest.to("health", "prometheus")).permitAll()
                        // 화면 파일. 데이터는 없고, 데이터는 아래 API 규칙이 막는다.
                        .requestMatchers(HttpMethod.GET, "/", "/index.html", "/app.js", "/style.css").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/users").permitAll() // 회원가입

                        // 관리자 기능
                        .requestMatchers("/api/admins/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/users").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/facilities/**", "/api/rooms/**").authenticated()
                        .requestMatchers("/api/facilities/**", "/api/rooms/**").hasRole("ADMIN")

                        // 여기 없는 주소는 모두 로그인해야 한다. 새 API를 만들고 깜빡해도 열리지 않는다.
                        .anyRequest().authenticated())
                // 로그인: POST /api/login, 폼 형식(userEmail=...&password=...)
                // 세션 만들기와 세션 ID 교체(세션 고정 공격 방지)는 Spring Security가 한다.
                .formLogin(form -> form
                        .loginProcessingUrl("/api/login")
                        .usernameParameter("userEmail")
                        .successHandler((request, response, authentication) -> {
                            Long userId = ((LoginUser) authentication.getPrincipal()).getUserId();
                            write(response, 200, UserResponse.from(userRepository.findById(userId).orElseThrow()));
                        })
                        .failureHandler((request, response, e) ->
                                error(response, 401, "이메일 또는 비밀번호가 올바르지 않습니다.")))
                .logout(logout -> logout
                        .logoutUrl("/api/logout")
                        .logoutSuccessHandler((request, response, authentication) -> response.setStatus(204)))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((request, response, ex) -> error(response, 401, "로그인이 필요합니다."))
                        .accessDeniedHandler((request, response, ex) -> error(response, 403, "권한이 없습니다.")))
                .cors(Customizer.withDefaults()) // WebConfig의 CORS 설정을 쓴다
                // CSRF 토큰 대신 아래 SameSite 쿠키로 막는다.
                .csrf(AbstractHttpConfigurer::disable)
                // 로그인 뒤 원래 페이지로 돌려보내는 기능. API에는 필요 없고, 켜 두면 비로그인 요청마다 세션이 생긴다.
                .requestCache(AbstractHttpConfigurer::disable)
                .build();
    }

    // 다른 사이트가 몰래 보낸 POST/PUT/DELETE에는 브라우저가 세션 쿠키를 붙이지 않는다.
    @Bean
    CookieSameSiteSupplier sameSiteSessionCookie() {
        return CookieSameSiteSupplier.ofLax();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    private void error(HttpServletResponse response, int status, String message) throws IOException {
        write(response, status, new ErrorResponse(status, message));
    }

    private void write(HttpServletResponse response, int status, Object body) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), body);
    }
}
