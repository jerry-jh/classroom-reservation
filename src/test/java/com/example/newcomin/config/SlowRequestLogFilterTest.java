package com.example.newcomin.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerMapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(OutputCaptureExtension.class)
class SlowRequestLogFilterTest {

    final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/users/42");
    final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void 느린_요청은_실제_주소_대신_주소_틀로_남긴다(CapturedOutput output) throws Exception {
        request.setQueryString("email=hong@example.com");
        new SlowRequestLogFilter(0).doFilter(request, response, (req, res) ->
                req.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/api/users/{userId}"));

        assertThat(output).containsPattern("SLOW_REQUEST method=GET path=/api/users/\\{userId} status=200 ms=\\d+")
                .doesNotContain("/42").doesNotContain("hong");
    }

    @Test
    void 처리_중_예외가_나면_500으로_남기고_예외는_그대로_던진다(CapturedOutput output) {
        assertThatThrownBy(() -> new SlowRequestLogFilter(0).doFilter(request, response, (req, res) -> {
            throw new IllegalStateException("실패");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(output).contains("status=500");
    }

    @Test
    void 빠른_요청은_남기지_않는다(CapturedOutput output) throws Exception {
        new SlowRequestLogFilter(60_000).doFilter(request, response, (req, res) -> { });

        assertThat(output).doesNotContain("SLOW_REQUEST");
    }
}
