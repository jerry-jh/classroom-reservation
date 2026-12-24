package com.example.newcomin.api;

import com.example.newcomin.entity.Post;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.web.bind.MethodArgumentNotValidException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 회원, 관리자, 시설, 강의실, 건의사항 API의 등록·수정·조회와 입력 검증
class ManagementApiTest extends ApiTestSupport {

    String userJson() {
        return """
                {"userId":%d,"userEmail":"kim@inha.edu","userName":"김인하","userRole":"STUDENT"}
                """.formatted(user.getUserId());
    }

    String adminJson() {
        return "{\"adminId\":%d,\"userId\":%s}".formatted(admin.getAdminId(), userJson());
    }

    String facilityJson() {
        return "{\"facilityId\":%d,\"facilityName\":\"하이테크관\"}".formatted(facility.getFacilityId());
    }

    String roomJson(String name, int capacity) {
        return """
                {"roomId":%d,"roomName":"%s","roomCapacity":%d,"adminId":%s,"facilityId":%s}
                """.formatted(room.getRoomId(), name, capacity, adminJson(), facilityJson());
    }

    // ---- 덮어쓰기 방지: 등록 요청에 기존 ID를 넣어도 기존 데이터는 그대로여야 한다 ----

    @Test
    void 회원_등록에_기존_ID를_넣어도_기존_회원을_덮어쓰지_않는다() throws Exception {
        send("POST", "/users", """
                {"userId":%d,"userEmail":"new@inha.edu","userName":"새회원","password":"password1"}
                """.formatted(user.getUserId())).andExpect(status().isCreated());
        assertThat(userRepository.findById(user.getUserId()).orElseThrow().getUserName()).isEqualTo("김인하");
        assertThat(userRepository.count()).isEqualTo(2);
    }

    @Test
    void 시설_등록에_기존_ID를_넣어도_기존_시설을_덮어쓰지_않는다() throws Exception {
        send("POST", "/facilities", """
                {"facilityId":%d,"facilityName":"새건물"}
                """.formatted(facility.getFacilityId())).andExpect(status().isCreated());
        assertThat(facilityRepository.findById(facility.getFacilityId()).orElseThrow().getFacilityName())
                .isEqualTo("하이테크관");
        assertThat(facilityRepository.count()).isEqualTo(2);
    }

    // ---- 응답 JSON 모양 (true: 필드가 빠지거나 더 있어도 실패) ----

    @Test
    void 조회_응답의_JSON_모양() throws Exception {
        get("/users/" + user.getUserId()).andExpect(content().json(userJson(), true));
        get("/users").andExpect(content().json("[" + userJson() + "]", true));
        get("/admins/" + admin.getAdminId()).andExpect(content().json(adminJson(), true));
        get("/admins").andExpect(content().json("[" + adminJson() + "]", true));
        get("/facilities/" + facility.getFacilityId()).andExpect(content().json(facilityJson(), true));
        get("/facilities").andExpect(content().json("[" + facilityJson() + "]", true));
        get("/rooms/" + room.getRoomId()).andExpect(content().json(roomJson("401호", 30), true));
        get("/rooms").andExpect(content().json("[" + roomJson("401호", 30) + "]", true));
    }

    // ---- 지금 되는 등록·수정 요청은 계속 되어야 한다 ----

    @Test
    void 관리자_등록은_평평한_모양_수정은_겹친_모양이다() throws Exception {
        send("POST", "/admins", "{\"userId\":%d}".formatted(user.getUserId())).andExpect(status().isCreated());
        assertThat(adminRepository.count()).isEqualTo(2);
        send("PUT", "/admins/" + admin.getAdminId(), "{\"userId\":{\"userId\":%d}}".formatted(user.getUserId()))
                .andExpect(status().isOk());
    }

    @Test
    void 강의실_등록() throws Exception {
        send("POST", "/rooms", """
                {"roomName":"402호","roomCapacity":20,"facilityId":{"facilityId":%d},"adminId":{"adminId":%d}}
                """.formatted(facility.getFacilityId(), admin.getAdminId())).andExpect(status().isCreated());
        assertThat(roomRepository.count()).isEqualTo(2);
    }

    @Test
    void 강의실_수정은_이름과_수용_인원만_있으면_된다() throws Exception {
        send("PUT", "/rooms/" + room.getRoomId(), "{\"roomName\":\"501호\",\"roomCapacity\":50}")
                .andExpect(status().isOk()).andExpect(content().json(roomJson("501호", 50), true));
    }

    @Test
    void 회원과_시설_수정() throws Exception {
        send("PUT", "/users/" + user.getUserId(), """
                {"userEmail":"lee@inha.edu","userName":"이인하","userRole":"STAFF"}""")
                .andExpect(status().isOk()).andExpect(content().json("""
                        {"userId":%d,"userEmail":"lee@inha.edu","userName":"이인하","userRole":"STAFF"}
                        """.formatted(user.getUserId()), true));
        send("PUT", "/facilities/" + facility.getFacilityId(), "{\"facilityName\":\"5호관\"}")
                .andExpect(status().isOk()).andExpect(content().json("""
                        {"facilityId":%d,"facilityName":"5호관"}
                        """.formatted(facility.getFacilityId()), true));
    }

    @Test
    void 건의사항_등록과_수정() throws Exception {
        send("POST", "/posts", """
                {"postTitle":"제목","postContent":"내용"}
                """).andExpect(status().isCreated());
        Post post = postRepository.findAll().get(0);
        String updated = """
                {"postId":%d,"postTitle":"새 제목","postContent":"새 내용","postDate":"2030-01-01T09:30:00","userId":%s}
                """.formatted(post.getPostId(), userJson());
        send("PUT", "/posts/" + post.getPostId(), """
                {"postTitle":"새 제목","postContent":"새 내용","postDate":"2030-01-01T09:30:00"}""")
                .andExpect(status().isOk()).andExpect(content().json(updated, true));
        get("/posts/" + post.getPostId()).andExpect(content().json(updated, true));
        get("/posts").andExpect(content().json("[" + updated + "]", true));
    }

    // ---- 입력 검증 ----

    @ParameterizedTest(name = "{0} {1} {2}")
    @CsvSource(delimiter = '|', textBlock = """
            POST | /users        | {"userName":"a","password":"password1"}
            POST | /users        | {"userEmail":"이메일아님","userName":"a","password":"password1"}
            POST | /users        | {"userEmail":"a@inha.edu","userName":" ","password":"password1"}
            POST | /users        | {"userEmail":"a@inha.edu","userName":"a"}
            POST | /users        | {"userEmail":"a@inha.edu","userName":"a","password":"short77"}
            PUT  | /users/1      | {"userEmail":"a@inha.edu","userName":"a"}
            POST | /admins       | {}
            PUT  | /admins/1     | {}
            PUT  | /admins/1     | {"userId":{}}
            POST | /facilities   | {}
            PUT  | /facilities/1 | {"facilityName":""}
            POST | /rooms        | {"roomName":"a","roomCapacity":10}
            POST | /rooms        | {"roomName":"a","roomCapacity":10,"facilityId":{}}
            POST | /rooms        | {"roomName":"a","roomCapacity":10,"facilityId":{"facilityId":1},"adminId":{}}
            POST | /rooms        | {"roomName":"a","roomCapacity":0,"facilityId":{"facilityId":1},"adminId":{"adminId":1}}
            PUT  | /rooms/1      | {"roomName":"a"}
            PUT  | /rooms/1      | {"roomCapacity":10}
            POST | /posts        | {"postContent":"b"}
            POST | /posts        | {"postTitle":"a"}
            POST | /posts        | {"postTitle":" ","postContent":"b"}
            PUT  | /posts/1      | {"postTitle":"a","postContent":"b"}
            """)
    void 잘못된_입력은_Valid가_400으로_막는다(String method, String path, String json) throws Exception {
        Exception cause = send(method, path, json).andExpect(status().isBadRequest())
                .andReturn().getResolvedException();
        assertThat(cause).isInstanceOf(MethodArgumentNotValidException.class);
    }
}
