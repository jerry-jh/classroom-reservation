package com.example.newcomin.api;

import com.example.newcomin.entity.Room;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 선택 항목(companions, adminId)이 없어도 500이 나지 않아야 한다.
class OptionalFieldApiTest extends ApiTestSupport {

    @ParameterizedTest(name = "[{0}]")
    @ValueSource(strings = {"", "\"companions\":null,", "\"companions\":[],"})
    void 동반자가_없어도_예약된다(String companions) throws Exception {
        send("POST", "/reservations", """
                {"userId":{"userId":%d},"roomId":{"roomId":%d},%s
                 "startTime":"2030-03-05T10:00:00","endTime":"2030-03-05T11:00:00","reservationDate":"2030-03-05"}
                """.formatted(user.getUserId(), room.getRoomId(), companions))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.companions").isEmpty());
        get("/reservations").andExpect(status().isOk()).andExpect(jsonPath("$[0].companions").isEmpty());
    }

    @ParameterizedTest(name = "[{0}]")
    @ValueSource(strings = {"", ",\"adminId\":null"})
    void 관리자가_없어도_강의실이_등록된다(String adminId) throws Exception {
        send("POST", "/rooms", """
                {"roomName":"402호","roomCapacity":20,"facilityId":{"facilityId":%d}%s}
                """.formatted(facility.getFacilityId(), adminId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.adminId").value((Object) null));
        Room saved = roomRepository.findAll().stream().filter(r -> r.getRoomName().equals("402호")).findFirst().orElseThrow();
        get("/rooms/" + saved.getRoomId()).andExpect(status().isOk());
    }

    @Test
    void 없는_관리자나_시설로_강의실을_등록하면_404() throws Exception {
        send("POST", "/rooms", """
                {"roomName":"402호","roomCapacity":20,"facilityId":{"facilityId":%d},"adminId":{"adminId":999999999}}
                """.formatted(facility.getFacilityId())).andExpect(status().isNotFound());
        send("POST", "/rooms", """
                {"roomName":"402호","roomCapacity":20,"facilityId":{"facilityId":999999999}}
                """).andExpect(status().isNotFound());
        assertThat(roomRepository.count()).isEqualTo(1);
    }
}
