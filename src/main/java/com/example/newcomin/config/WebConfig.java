package com.example.newcomin.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// CORS 관련 설정(포트 문제 해결을 위해서)
@Configuration
public class WebConfig implements WebMvcConfigurer {

    // 환경변수 CORS_ALLOWED_ORIGINS에 쉼표로 여러 개 넣을 수 있다. 없으면 로컬 프론트만 허용한다.
    private final String[] allowedOrigins;

    public WebConfig(@Value("${CORS_ALLOWED_ORIGINS:http://localhost:3000}") String[] allowedOrigins) {
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {

        // 모든 경로에 대해 CORS 설정 추가
        registry.addMapping("/**")

                // 환경변수로 받은 프론트 주소만 허용
                .allowedOrigins(allowedOrigins)

                // GET, POST, PUT, DELETE 메서드 허용
                .allowedMethods("GET", "POST", "PUT", "DELETE")

                // 모든 요청 헤더 허용
                .allowedHeaders("*")

                // 인증 정보(쿠키)를 요청에 포함
                .allowCredentials(true)

                // 3600초(1시간)마다 사전 요청의 결과를 캐시
                .maxAge(3600);
    }
}