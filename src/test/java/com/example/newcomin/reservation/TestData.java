package com.example.newcomin.reservation;

import com.example.newcomin.entity.Room;
import com.example.newcomin.entity.User;

class TestData {
    static User user(String key) {
        User u = new User();
        u.setUserEmail(key + "@inha.edu");
        u.setUserName(key);
        u.setUserRole("STUDENT");
        return u;
    }

    static Room room(String name) {
        Room r = new Room();
        r.setRoomName(name);
        r.setRoomCapacity(30);
        return r;
    }
}
