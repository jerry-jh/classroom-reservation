package com.example.newcomin.api;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// CORS_ALLOWED_ORIGINS로 넣은 주소만 허용하는지 확인한다.
@SpringBootTest(properties = "CORS_ALLOWED_ORIGINS=https://comin.example,https://admin.comin.example")
@AutoConfigureMockMvc
class CorsTest {

    @Autowired MockMvc mockMvc;

    // 브라우저가 진짜 요청 전에 보내는 사전 요청
    ResultActions preflight(String origin) throws Exception {
        return mockMvc.perform(options("/api/rooms")
                .header("Origin", origin).header("Access-Control-Request-Method", "POST"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://comin.example", "https://admin.comin.example"})
    void 환경변수에_넣은_주소는_모두_허용한다(String origin) throws Exception {
        preflight(origin).andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", origin));
    }

    @Test
    void 넣지_않은_주소는_거부한다() throws Exception {
        preflight("https://other.example").andExpect(status().isForbidden());
    }
}
