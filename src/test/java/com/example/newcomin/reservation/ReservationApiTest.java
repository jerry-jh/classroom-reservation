package com.example.newcomin.reservation;

import com.example.newcomin.entity.*;
import com.example.newcomin.repository.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.MethodArgumentNotValidException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 예약 API를 HTTP 요청으로 검증한다. (JSON 모양 + 잘못된 입력은 400)
@SpringBootTest
@AutoConfigureMockMvc
class ReservationApiTest {

    @Autowired MockMvc mockMvc;
    @Autowired ReservationRepository reservationRepository;
    @Autowired RoomRepository roomRepository;
    @Autowired AdminRepository adminRepository;
    @Autowired FacilityRepository facilityRepository;
    @Autowired UserRepository userRepository;

    User user;
    Room room;
    Admin admin;
    Facility facility;

    @BeforeEach
    void setUp() {
        cleanUp();
        user = userRepository.save(TestData.user("api"));
        admin = new Admin();
        admin.setUserId(user);
        admin = adminRepository.save(admin);
        facility = new Facility();
        facility.setFacilityName("하이테크관");
        facility = facilityRepository.save(facility);
        room = TestData.room("401호");
        room.setAdminId(admin);
        room.setFacilityId(facility);
        room = roomRepository.save(room);
    }

    // 다른 테스트가 users를 지울 때 admins가 남아 있으면 외래 키 오류가 나므로 끝나고도 비운다.
    @AfterEach
    void cleanUp() {
        reservationRepository.deleteAll();
        roomRepository.deleteAll();
        adminRepository.deleteAll();
        facilityRepository.deleteAll();
        userRepository.deleteAll();
    }

    String validRequest() {
        return """
                {"userId":{"userId":%d},"roomId":{"roomId":%d},"companions":[%d],
                 "startTime":"2030-03-05T10:00:00","endTime":"2030-03-05T11:00:00","reservationDate":"2030-03-05"}
                """.formatted(user.getUserId(), room.getRoomId(), user.getUserId());
    }

    ResultActions reserve(String json) throws Exception {
        return mockMvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    String expectedReservation(String startTime, String endTime) {
        Long id = reservationRepository.findAll().get(0).getReservationId();
        String userJson = """
                {"userId":%d,"userEmail":"api@inha.edu","userName":"api","userRole":"STUDENT"}
                """.formatted(user.getUserId());
        return """
                {"reservationId":%d,"reservationStatus":"RESERVED","reservationDate":"2030-03-05",
                 "startTime":"%s","endTime":"%s","companions":[%d],
                 "roomId":{"roomId":%d,"roomName":"401호","roomCapacity":30,
                           "adminId":{"adminId":%d,"userId":%s},
                           "facilityId":{"facilityId":%d,"facilityName":"하이테크관"}},
                 "userId":%s}
                """.formatted(id, startTime, endTime, user.getUserId(), room.getRoomId(),
                admin.getAdminId(), userJson, facility.getFacilityId(), userJson);
    }

    // json(..., true): 필드가 빠지거나 더 있어도 실패한다.
    @Test
    void 등록_응답의_JSON_모양() throws Exception {
        ResultActions result = reserve(validRequest()).andExpect(status().isCreated());
        result.andExpect(content().json(expectedReservation("2030-03-05T10:00:00", "2030-03-05T11:00:00"), true));
    }

    @Test
    void 조회_응답의_JSON_모양() throws Exception {
        reserve(validRequest()).andExpect(status().isCreated());
        Long id = reservationRepository.findAll().get(0).getReservationId();
        String one = expectedReservation("10:00", "11:00");
        mockMvc.perform(get("/api/reservations/" + id)).andExpect(content().json(one, true));
        for (String url : new String[]{"", "/user/" + user.getUserId(), "/room/" + room.getRoomId()}) {
            mockMvc.perform(get("/api/reservations" + url)).andExpect(content().json("[" + one + "]", true));
        }
    }

    // 정상 요청에서 한 곳만 바꿔서 보낸다.
    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            userId가 없음          | "userId":\\{"userId":\\d+\\},           | ''
            안쪽 userId가 없음     | "userId":\\{"userId":\\d+\\}            | "userId":{}
            안쪽 userId가 null     | "userId":\\{"userId":\\d+\\}            | "userId":{"userId":null}
            roomId가 없음          | "roomId":\\{"roomId":\\d+\\},           | ''
            안쪽 roomId가 없음     | "roomId":\\{"roomId":\\d+\\}            | "roomId":{}
            안쪽 roomId가 null     | "roomId":\\{"roomId":\\d+\\}            | "roomId":{"roomId":null}
            시작 시각이 없음       | "startTime":"[^"]+",                    | ''
            종료 시각이 없음       | "endTime":"[^"]+",                      | ''
            예약 날짜가 null       | "reservationDate":"[^"]+"               | "reservationDate":null
            동반자 ID가 null       | "companions":\\[\\d+\\]                 | "companions":[null]
            """)
    void 잘못된_입력은_400이고_저장되지_않는다(String name, String target, String replacement) throws Exception {
        String json = validRequest().replaceFirst(target, replacement);
        assertThat(json).isNotEqualTo(validRequest());
        Exception cause = reserve(json).andExpect(status().isBadRequest()).andReturn().getResolvedException();
        // 다른 오류가 우연히 400이 된 게 아니라 @Valid가 막았는지 확인한다.
        assertThat(cause).isInstanceOf(MethodArgumentNotValidException.class);
        assertThat(reservationRepository.count()).isZero();
    }

    // 두 값을 비교하는 규칙이라 @Valid가 아니라 서비스가 막는다.
    @Test
    void 종료가_시작보다_빠르면_400() throws Exception {
        reserve(validRequest().replace("T11:00:00", "T09:00:00")).andExpect(status().isBadRequest());
        assertThat(reservationRepository.count()).isZero();
    }

    @Test
    void 이미_예약된_시간이면_409() throws Exception {
        reserve(validRequest()).andExpect(status().isCreated());
        reserve(validRequest()).andExpect(status().isConflict());
        assertThat(reservationRepository.count()).isEqualTo(1);
    }
}
