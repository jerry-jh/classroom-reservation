package com.example.newcomin.api;

import com.example.newcomin.entity.User;
import com.example.newcomin.security.LoginUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 오류가 400/404/409로 나가고, 모양이 {"status":..., "message":...}로 같은지 확인한다.
class ErrorApiTest extends ApiTestSupport {

    static final long NONE = 999999999L; // 없는 ID

    String error(int status, String message) {
        return "{\"status\":%d,\"message\":\"%s\"}".formatted(status, message);
    }

    // 로그인한 뒤 회원 정보가 지워진 사람
    LoginUser deletedUser() {
        User deleted = new User();
        deleted.setUserId(NONE);
        deleted.setUserEmail("deleted@inha.edu");
        return new LoginUser(deleted, false);
    }

    String reservation(long roomId, long companionId) {
        return """
                {"roomId":{"roomId":%d},"companions":[%d],
                 "startTime":"2030-03-05T10:00:00","endTime":"2030-03-05T11:00:00","reservationDate":"2030-03-05"}
                """.formatted(roomId, companionId);
    }

    // ---- 400 ----

    @Test
    void 검증_실패는_400과_이유를_준다() throws Exception {
        send("POST", "/facilities", "{}").andExpect(status().isBadRequest())
                .andExpect(content().json(error(400, "시설 이름은 필수입니다."), true));
    }

    @Test
    void 깨진_JSON과_숫자가_아닌_ID는_400() throws Exception {
        send("POST", "/users", "{깨진 JSON").andExpect(status().isBadRequest())
                .andExpect(content().json(error(400, "요청 본문을 읽을 수 없습니다. JSON 형식을 확인해 주세요."), true));
        get("/users/abc").andExpect(status().isBadRequest())
                .andExpect(content().json(error(400, "주소에 들어간 값의 형식이 잘못됐습니다."), true));
    }

    @Test
    void 종료가_시작보다_빠르면_400() throws Exception {
        String json = reservation(room.getRoomId(), user.getUserId()).replace("T11:", "T09:");
        send("POST", "/reservations", json).andExpect(status().isBadRequest())
                .andExpect(content().json(error(400, "종료 시각은 시작 시각보다 뒤여야 합니다."), true));
    }

    // ---- 404 ----

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource(delimiter = '|', textBlock = """
            GET    | /users/999999999             | 사용자   |
            PUT    | /users/999999999             | 사용자   | {"userEmail":"a@inha.edu","userName":"a","userRole":"STUDENT"}
            DELETE | /users/999999999             | 사용자   |
            GET    | /admins/999999999            | 관리자   |
            POST   | /admins                      | 사용자   | {"userId":999999999}
            DELETE | /admins/999999999            | 관리자   |
            GET    | /facilities/999999999        | 시설     |
            PUT    | /facilities/999999999        | 시설     | {"facilityName":"a"}
            GET    | /rooms/999999999             | 강의실   |
            PUT    | /rooms/999999999             | 강의실   | {"roomName":"a","roomCapacity":1}
            DELETE | /rooms/999999999             | 강의실   |
            GET    | /posts/999999999             | 건의사항 |
            PUT    | /posts/999999999             | 건의사항 | {"postTitle":"a","postContent":"b","postDate":"2030-01-01T00:00:00"}
            DELETE | /posts/999999999             | 건의사항 |
            GET    | /reservations/999999999      | 예약     |
            GET    | /reservations/user/999999999 | 사용자   |
            GET    | /reservations/room/999999999 | 강의실   |
            DELETE | /reservations/999999999      | 예약     |
            """)
    void 없는_데이터는_404(String method, String path, String what, String json) throws Exception {
        (json == null ? (method.equals("GET") ? get(path) : delete(path)) : send(method, path, json))
                .andExpect(status().isNotFound())
                .andExpect(content().json(error(404, "존재하지 않는 " + what + "입니다."), true));
    }

    @Test
    void 예약할_때_사용자나_강의실이나_동반자가_없으면_404() throws Exception {
        long u = user.getUserId(), r = room.getRoomId();
        send("POST", "/reservations", reservation(NONE, u)).andExpect(status().isNotFound())
                .andExpect(content().json(error(404, "존재하지 않는 강의실입니다."), true));
        send("POST", "/reservations", reservation(r, NONE)).andExpect(status().isNotFound())
                .andExpect(content().json(error(404, "존재하지 않는 사용자입니다."), true));
        assertThat(reservationRepository.count()).isZero();
    }

    @Test
    void 로그인한_뒤_탈퇴한_사용자는_예약도_건의도_404() throws Exception {
        loginUser = deletedUser();
        send("POST", "/reservations", reservation(room.getRoomId(), user.getUserId())).andExpect(status().isNotFound())
                .andExpect(content().json(error(404, "존재하지 않는 사용자입니다."), true));
        send("POST", "/posts", "{\"postTitle\":\"a\",\"postContent\":\"b\"}").andExpect(status().isNotFound())
                .andExpect(content().json(error(404, "존재하지 않는 사용자입니다."), true));
        assertThat(reservationRepository.count()).isZero();
        assertThat(postRepository.count()).isZero();
    }

    // ---- 409 ----

    @Test
    void 중복_예약은_409() throws Exception {
        String json = reservation(room.getRoomId(), user.getUserId());
        send("POST", "/reservations", json).andExpect(status().isCreated());
        send("POST", "/reservations", json).andExpect(status().isConflict())
                .andExpect(content().json(error(409, "이미 예약된 시간대입니다."), true));
        assertThat(reservationRepository.count()).isEqualTo(1);
    }
}
