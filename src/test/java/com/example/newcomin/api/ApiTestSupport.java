package com.example.newcomin.api;

import com.example.newcomin.security.LoginUser;
import com.example.newcomin.entity.*;
import com.example.newcomin.repository.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

// API 테스트가 같이 쓰는 준비 작업: 회원, 관리자, 시설, 강의실을 하나씩 만들어 둔다.
@SpringBootTest
@AutoConfigureMockMvc
abstract class ApiTestSupport {

    @Autowired MockMvc mockMvc;
    @Autowired ReservationRepository reservationRepository;
    @Autowired PostRepository postRepository;
    @Autowired RoomRepository roomRepository;
    @Autowired AdminRepository adminRepository;
    @Autowired FacilityRepository facilityRepository;
    @Autowired UserRepository userRepository;

    // 요청을 보내는 사람. 기본은 관리자(user)이고, 권한 검사는 AuthApiTest에서 실제 로그인으로 확인한다.
    LoginUser loginUser;
    User user;
    Admin admin;
    Facility facility;
    Room room;

    @BeforeEach
    void setUp() {
        cleanUp();
        user = new User();
        user.setUserEmail("kim@inha.edu");
        user.setUserName("김인하");
        user.setUserRole("STUDENT");
        user = userRepository.save(user);
        admin = new Admin();
        admin.setUserId(user);
        admin = adminRepository.save(admin);
        loginUser = new LoginUser(user, true);
        facility = new Facility();
        facility.setFacilityName("하이테크관");
        facility = facilityRepository.save(facility);
        room = new Room();
        room.setRoomName("401호");
        room.setRoomCapacity(30);
        room.setAdminId(admin);
        room.setFacilityId(facility);
        room = roomRepository.save(room);
    }

    // 외래 키 때문에 참조하는 쪽부터 지운다. 다른 테스트에 영향이 없게 끝나고도 비운다.
    @AfterEach
    void cleanUp() {
        reservationRepository.deleteAll();
        postRepository.deleteAll();
        roomRepository.deleteAll();
        adminRepository.deleteAll();
        facilityRepository.deleteAll();
        userRepository.deleteAll();
    }

    ResultActions send(String method, String path, String json) throws Exception {
        return mockMvc.perform(request(HttpMethod.valueOf(method), "/api" + path).with(user(loginUser))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    ResultActions get(String path) throws Exception {
        return mockMvc.perform(request(HttpMethod.GET, "/api" + path).with(user(loginUser)));
    }

    ResultActions delete(String path) throws Exception {
        return mockMvc.perform(request(HttpMethod.DELETE, "/api" + path).with(user(loginUser)));
    }
}
