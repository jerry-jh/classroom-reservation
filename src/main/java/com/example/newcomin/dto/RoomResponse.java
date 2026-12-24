package com.example.newcomin.dto;

import com.example.newcomin.entity.Room;

public record RoomResponse(Long roomId, String roomName, Integer roomCapacity,
                           AdminResponse adminId, FacilityResponse facilityId) {

    public static RoomResponse from(Room room) {
        if (room == null) return null;
        return new RoomResponse(room.getRoomId(), room.getRoomName(), room.getRoomCapacity(),
                AdminResponse.from(room.getAdminId()), FacilityResponse.from(room.getFacilityId()));
    }
}
