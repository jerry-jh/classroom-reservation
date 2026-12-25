package com.example.newcomin.api;

import com.example.newcomin.entity.*;
import com.example.newcomin.security.AdminInitializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 가짜 로그인이 아니라 실제로 가입하고 로그인한 세션으로 권한을 확인한다.
class AuthApiTest extends ApiTestSupport {

    static final String PASSWORD = "password1";

    @Autowired PasswordEncoder passwordEncoder;

    MockHttpSession kim; // 일반 회원, 예약과 건의사항의 주인
    MockHttpSession lee; // 다른 일반 회원
    MockHttpSession adminSession;
    User kimUser;
    Reservation kimReservation;
    Post kimPost;

    @BeforeEach
    void signUpAndLogin() throws Exception {
        signUp("kim2@inha.edu").andExpect(status().isCreated());
        signUp("lee2@inha.edu").andExpect(status().isCreated());
        user.setPassword(passwordEncoder.encode(PASSWORD)); // ApiTestSupport가 만든 관리자
        userRepository.save(user);
        kim = login("kim2@inha.edu");
        lee = login("lee2@inha.edu");
        adminSession = login(user.getUserEmail());
        kimUser = userRepository.findByUserEmail("kim2@inha.edu").orElseThrow();

        LocalDate day = LocalDate.of(2030, 3, 5);
        kimReservation = reservationRepository.save(new Reservation(null, ReservationStatus.RESERVED,
                day.atTime(10, 0), day.atTime(11, 0), day, List.of(), room, kimUser));
        kimPost = postRepository.save(new Post(null, "제목", "내용", LocalDateTime.now(), kimUser));
    }

    ResultActions signUp(String email) throws Exception {
        return as(null, "POST", "/users",
                "{\"userEmail\":\"%s\",\"userName\":\"회원\",\"password\":\"%s\"}".formatted(email, PASSWORD));
    }

    ResultActions tryLogin(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/login").param("userEmail", email).param("password", password));
    }

    MockHttpSession login(String email) throws Exception {
        return (MockHttpSession) tryLogin(email, PASSWORD).andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }

    ResultActions as(MockHttpSession session, String method, String path, String json) throws Exception {
        MockHttpServletRequestBuilder request = request(HttpMethod.valueOf(method), "/api" + path);
        if (session != null) request.session(session);
        if (json != null) request.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(request);
    }

    // ---- 가입 ----

    @Test
    void 비밀번호는_BCrypt로_저장되고_응답에_나오지_않는다() throws Exception {
        signUp("new@inha.edu").andExpect(status().isCreated()).andExpect(jsonPath("$.password").doesNotExist());
        String saved = userRepository.findByUserEmail("new@inha.edu").orElseThrow().getPassword();
        assertThat(saved).startsWith("$2").isNotEqualTo(PASSWORD);
        assertThat(passwordEncoder.matches(PASSWORD, saved)).isTrue();
    }

    @Test
    void 회원가입으로_관리자가_될_수_없다() throws Exception {
        as(null, "POST", "/users", """
                {"userEmail":"hacker@inha.edu","userName":"a","password":"password1","userRole":"ADMIN",
                 "admin":true,"admins":[{"adminId":1}],"authorities":["ROLE_ADMIN"]}""")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.userRole").value("STUDENT"));
        MockHttpSession hacker = login("hacker@inha.edu");
        as(hacker, "GET", "/admins", null).andExpect(status().isForbidden());

        // 스스로 관리자로 등록하거나 역할을 바꿀 수도 없다.
        Long id = userRepository.findByUserEmail("hacker@inha.edu").orElseThrow().getUserId();
        as(hacker, "POST", "/admins", "{\"userId\":%d}".formatted(id)).andExpect(status().isForbidden());
        as(hacker, "PUT", "/users/" + id, """
                {"userEmail":"hacker@inha.edu","userName":"a","userRole":"ADMIN"}""").andExpect(status().isForbidden());
        assertThat(adminRepository.count()).isEqualTo(1);
        assertThat(userRepository.findById(id).orElseThrow().getUserRole()).isEqualTo("STUDENT");
    }

    @Test
    void 이미_가입한_이메일은_409() throws Exception {
        signUp("kim2@inha.edu").andExpect(status().isConflict())
                .andExpect(content().json("{\"status\":409,\"message\":\"이미 가입한 이메일입니다.\"}", true));
        as(lee, "PUT", "/users/" + userRepository.findByUserEmail("lee2@inha.edu").orElseThrow().getUserId(), """
                {"userEmail":"kim2@inha.edu","userName":"a","userRole":"STUDENT"}""").andExpect(status().isConflict());
    }

    // ---- 로그인 ----

    @Test
    void 비밀번호가_틀리거나_없는_이메일이면_같은_401을_준다() throws Exception {
        String expected = "{\"status\":401,\"message\":\"이메일 또는 비밀번호가 올바르지 않습니다.\"}";
        tryLogin("kim2@inha.edu", "wrong-password").andExpect(status().isUnauthorized())
                .andExpect(content().json(expected, true));
        tryLogin("nobody@inha.edu", PASSWORD).andExpect(status().isUnauthorized())
                .andExpect(content().json(expected, true));
    }

    @Test
    void 비밀번호가_없는_예전_회원은_로그인할_수_없다() throws Exception {
        kimUser.setPassword(null);
        userRepository.save(kimUser);
        tryLogin("kim2@inha.edu", "").andExpect(status().isUnauthorized());
        tryLogin("kim2@inha.edu", PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void 로그인하면_세션_ID가_바뀌고_로그아웃하면_세션이_끝난다() throws Exception {
        MockHttpSession before = new MockHttpSession();
        String oldId = before.getId();
        mockMvc.perform(post("/api/login").session(before)
                .param("userEmail", "kim2@inha.edu").param("password", PASSWORD)).andExpect(status().isOk());
        assertThat(before.getId()).isNotEqualTo(oldId);

        as(before, "GET", "/users/me", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.userEmail").value("kim2@inha.edu"));
        as(before, "POST", "/logout", null).andExpect(status().isNoContent());
        assertThat(before.isInvalid()).isTrue();
    }

    // ---- 로그인하지 않으면 401 ----

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({"GET,/reservations", "POST,/reservations", "DELETE,/reservations/1", "GET,/rooms", "POST,/rooms",
            "GET,/users", "GET,/users/me", "GET,/users/1", "GET,/admins", "POST,/admins", "GET,/facilities",
            "GET,/posts", "POST,/posts", "GET,/not-exist"})
    void 로그인하지_않으면_401(String method, String path) throws Exception {
        as(null, method, path, "{}").andExpect(status().isUnauthorized())
                .andExpect(content().json("{\"status\":401,\"message\":\"로그인이 필요합니다.\"}", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/index.html", "/app.js", "/style.css"})
    void 화면_파일은_로그인하지_않아도_열린다(String path) throws Exception {
        mockMvc.perform(request(HttpMethod.GET, path)).andExpect(status().isOk());
    }

    @Test
    void 내_정보에_관리자인지_나온다() throws Exception {
        as(kim, "GET", "/users/me", null).andExpect(jsonPath("$.admin").value(false));
        as(adminSession, "GET", "/users/me", null).andExpect(jsonPath("$.admin").value(true));
    }

    // ---- 관리자 기능은 관리자만 ----

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource(delimiter = '|', textBlock = """
            GET    | /admins       |
            GET    | /admins/1     |
            POST   | /admins       | {"userId":1}
            PUT    | /admins/1     | {"userId":{"userId":1}}
            DELETE | /admins/1     |
            GET    | /users        |
            POST   | /facilities   | {"facilityName":"a"}
            PUT    | /facilities/1 | {"facilityName":"a"}
            POST   | /rooms        | {"roomName":"a","roomCapacity":1,"facilityId":{"facilityId":1}}
            PUT    | /rooms/1      | {"roomName":"a","roomCapacity":1}
            DELETE | /rooms/1      |
            """)
    void 일반_회원이_관리자_기능을_쓰면_403(String method, String path, String json) throws Exception {
        as(kim, method, path, json).andExpect(status().isForbidden())
                .andExpect(content().json("{\"status\":403,\"message\":\"권한이 없습니다.\"}", true));
    }

    @Test
    void 관리자는_관리자_기능을_쓸_수_있다() throws Exception {
        as(adminSession, "GET", "/users", null).andExpect(status().isOk());
        as(adminSession, "POST", "/facilities", "{\"facilityName\":\"새건물\"}").andExpect(status().isCreated());
        as(adminSession, "POST", "/admins", "{\"userId\":%d}".formatted(kimUser.getUserId()))
                .andExpect(status().isCreated());
        // 새로 등록된 관리자는 다시 로그인하면 관리자 기능을 쓸 수 있다.
        as(login("kim2@inha.edu"), "GET", "/admins", null).andExpect(status().isOk());
    }

    // ---- 본인 것만 ----

    @Test
    void 남의_예약을_삭제하면_403이고_예약은_남는다() throws Exception {
        as(lee, "DELETE", "/reservations/" + kimReservation.getReservationId(), null).andExpect(status().isForbidden())
                .andExpect(content().json("{\"status\":403,\"message\":\"권한이 없습니다.\"}", true));
        assertThat(reservationRepository.count()).isEqualTo(1);
    }

    @Test
    void 내_예약은_삭제할_수_있다() throws Exception {
        as(kim, "DELETE", "/reservations/" + kimReservation.getReservationId(), null).andExpect(status().isOk());
        assertThat(reservationRepository.count()).isZero();
    }

    @Test
    void 관리자는_남의_예약도_삭제할_수_있다() throws Exception {
        as(adminSession, "DELETE", "/reservations/" + kimReservation.getReservationId(), null).andExpect(status().isOk());
        assertThat(reservationRepository.count()).isZero();
    }

    @Test
    void 요청에_남의_userId를_넣어도_로그인한_사람의_예약이_된다() throws Exception {
        as(lee, "POST", "/reservations", """
                {"userId":{"userId":%d},"roomId":{"roomId":%d},
                 "startTime":"2030-03-06T10:00:00","endTime":"2030-03-06T11:00:00","reservationDate":"2030-03-06"}
                """.formatted(kimUser.getUserId(), room.getRoomId())).andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId.userEmail").value("lee2@inha.edu"));
    }

    @Test
    void 남의_건의사항과_회원_정보는_건드릴_수_없다() throws Exception {
        String post = "/posts/" + kimPost.getPostId(), kimPath = "/users/" + kimUser.getUserId();
        String postJson = "{\"postTitle\":\"a\",\"postContent\":\"b\",\"postDate\":\"2030-01-01T00:00:00\"}";
        String userJson = "{\"userEmail\":\"kim2@inha.edu\",\"userName\":\"새이름\",\"userRole\":\"STUDENT\"}";
        as(lee, "PUT", post, postJson).andExpect(status().isForbidden());
        as(lee, "DELETE", post, null).andExpect(status().isForbidden());
        as(lee, "GET", kimPath, null).andExpect(status().isForbidden());
        as(lee, "PUT", kimPath, userJson).andExpect(status().isForbidden());
        as(lee, "DELETE", kimPath, null).andExpect(status().isForbidden());

        as(kim, "PUT", post, postJson).andExpect(status().isOk());
        as(kim, "GET", kimPath, null).andExpect(status().isOk());
        as(kim, "PUT", kimPath, userJson).andExpect(status().isOk()).andExpect(jsonPath("$.userName").value("새이름"));
        as(kim, "DELETE", post, null).andExpect(status().isOk());
    }

    // ---- 첫 관리자 ----

    AdminInitializer initializer(String email) {
        return new AdminInitializer(userRepository, adminRepository, passwordEncoder, email, PASSWORD);
    }

    @Test
    void 환경변수로_첫_관리자를_만들고_다시_켜도_늘지_않는다() throws Exception {
        initializer("root@inha.edu").run(null);
        initializer("root@inha.edu").run(null);
        assertThat(adminRepository.count()).isEqualTo(2); // ApiTestSupport가 만든 1명 + 1명
        as(login("root@inha.edu"), "GET", "/admins", null).andExpect(status().isOk());
    }

    @Test
    void 이미_가입한_일반_회원은_환경변수로_관리자가_되지_않는다() throws Exception {
        initializer("kim2@inha.edu").run(null);
        assertThat(adminRepository.count()).isEqualTo(1);
        as(login("kim2@inha.edu"), "GET", "/admins", null).andExpect(status().isForbidden());
    }

    // ---- 프론트(다른 포트)에서 로그인할 때 필요한 CORS ----

    @Test
    void 로그인과_401_응답에도_CORS_헤더가_붙는다() throws Exception {
        String origin = "http://localhost:3000";
        mockMvc.perform(post("/api/login").header("Origin", origin)
                        .param("userEmail", "kim2@inha.edu").param("password", PASSWORD))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", origin))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        mockMvc.perform(request(HttpMethod.GET, "/api/rooms").header("Origin", origin))
                .andExpect(status().isUnauthorized()).andExpect(header().string("Access-Control-Allow-Origin", origin));
    }
}
