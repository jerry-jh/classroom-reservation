package com.example.newcomin.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;

// 1초 이상 걸린 요청을 한 줄로 남긴다. scripts/log_summary.py가 이 줄을 세므로 모양을 바꾸면 같이 고친다.
@Component
@Order(Ordered.HIGHEST_PRECEDENCE) // 로그인 처리 시간까지 재려면 Spring Security보다 앞이어야 한다
public class SlowRequestLogFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(SlowRequestLogFilter.class);

    private final long thresholdMs;

    public SlowRequestLogFilter(@Value("${slow-request-ms:1000}") long thresholdMs) {
        this.thresholdMs = thresholdMs;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        boolean failed = true;
        try {
            chain.doFilter(request, response);
            failed = false;
        } finally {
            long ms = (System.nanoTime() - start) / 1_000_000;
            if (ms >= thresholdMs) {
                // 실제 주소에는 번호나 이용자가 넣은 글자가 있으므로 /api/users/{userId} 같은 틀만 남긴다.
                Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
                log.info("SLOW_REQUEST method={} path={} status={} ms={}", request.getMethod(),
                        pattern == null ? "(로그인·기타)" : pattern, failed ? 500 : response.getStatus(), ms);
            }
        }
    }
}
