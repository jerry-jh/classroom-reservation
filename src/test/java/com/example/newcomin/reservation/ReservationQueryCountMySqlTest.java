package com.example.newcomin.reservation;

import com.example.newcomin.entity.*;
import com.example.newcomin.repository.*;
import com.example.newcomin.security.LoginUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 예약 100건을 전체 조회할 때 SQL이 몇 개 나가는지 실제 MySQL에서 센다.
// 서비스를 직접 부르지 않고 HTTP로 조회한다. JSON을 만드는 동안 나가는 SQL까지 세기 위해서다.
@SpringBootTest(properties = "spring.jpa.properties.hibernate.session_factory.statement_inspector="
        + "com.example.newcomin.reservation.SqlSpy")
@AutoConfigureMockMvc
@ActiveProfiles("mysql")
class ReservationQueryCountMySqlTest {

    static final int RESERVATIONS = 100;
    static final int ROOMS = 10;
    static final int MAX_SQL = 20;

    @Autowired MockMvc mockMvc;
    @Autowired ReservationRepository reservationRepository;
    @Autowired RoomRepository roomRepository;
    @Autowired AdminRepository adminRepository;
    @Autowired FacilityRepository facilityRepository;
    @Autowired UserRepository userRepository;

    List<User> users;

    // 회원 100명이 강의실 10개를 한 건씩 예약하고, 예약마다 동반자가 2명 있다.
    @BeforeEach
    void setUp() {
        cleanUp();
        List<User> newUsers = new ArrayList<>();
        for (int i = 0; i < RESERVATIONS; i++) newUsers.add(TestData.user("query" + i));
        users = userRepository.saveAll(newUsers);

        Admin admin = new Admin();
        admin.setUserId(users.get(0));
        admin = adminRepository.save(admin);
        Facility facility = new Facility();
        facility.setFacilityName("하이테크관");
        facility = facilityRepository.save(facility);

        List<Room> newRooms = new ArrayList<>();
        for (int i = 0; i < ROOMS; i++) {
            Room room = TestData.room((401 + i) + "호");
            room.setAdminId(admin);
            room.setFacilityId(facility);
            newRooms.add(room);
        }
        List<Room> rooms = roomRepository.saveAll(newRooms);

        List<Reservation> reservations = new ArrayList<>();
        for (int i = 0; i < RESERVATIONS; i++) {
            LocalDateTime start = LocalDateTime.of(2030, 3, 5, 10, 0).plusDays(i);
            Reservation r = new Reservation();
            r.setUserId(users.get(i));
            r.setRoomId(rooms.get(i % ROOMS));
            r.setCompanions(new ArrayList<>(List.of(companion(i, 1), companion(i, 2))));
            r.setReservationStatus(ReservationStatus.RESERVED);
            r.setStartTime(start);
            r.setEndTime(start.plusHours(1));
            r.setReservationDate(start.toLocalDate());
            reservations.add(r);
        }
        reservationRepository.saveAll(reservations);
    }

    @AfterEach
    void cleanUp() {
        reservationRepository.deleteAll();
        roomRepository.deleteAll();
        adminRepository.deleteAll();
        facilityRepository.deleteAll();
        userRepository.deleteAll();
    }

    // i번째 예약자 바로 뒤의 회원들이 동반자다.
    Long companion(int i, int offset) {
        return users.get((i + offset) % RESERVATIONS).getUserId();
    }

    @Test
    void 예약_100건_전체_조회는_SQL_20개_이하() throws Exception {
        ResultActions[] result = new ResultActions[1];
        int sql = SqlSpy.count(() -> result[0] = getAllReservations());
        System.out.printf("[측정] 예약 %d건 전체 조회: SQL %d개%n", RESERVATIONS, sql);

        // SQL만 줄고 응답 내용이 빠지거나 중복되면 안 된다.
        result[0].andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(RESERVATIONS)))
                .andExpect(jsonPath("$[*].companions", everyItem(hasSize(2))))
                .andExpect(jsonPath("$[*].userId.userName", hasSize(RESERVATIONS)))
                .andExpect(jsonPath("$[*].roomId.facilityId.facilityName", hasSize(RESERVATIONS)));

        assertThat(sql).as("예약 %d건 전체 조회의 SQL 수", RESERVATIONS).isLessThanOrEqualTo(MAX_SQL);
    }

    ResultActions getAllReservations() {
        try {
            return mockMvc.perform(get("/api/reservations").with(user(new LoginUser(users.get(0), false))));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
