package com.example.newcomin.service.impl;

import com.example.newcomin.entity.Room;
import com.example.newcomin.entity.Admin;
import com.example.newcomin.entity.Facility;
import com.example.newcomin.exception.InvalidRequestException;
import com.example.newcomin.exception.NotFoundException;
import com.example.newcomin.repository.AdminRepository;
import com.example.newcomin.repository.RoomRepository;
import com.example.newcomin.repository.FacilityRepository;
import com.example.newcomin.service.RoomService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class RoomServiceImpl implements RoomService {
    private final RoomRepository roomRepository;
    private final FacilityRepository facilityRepository; // FacilityRepository 주입 추가
    private final AdminRepository adminRepository;

    @Autowired
    public RoomServiceImpl(RoomRepository roomRepository,
                           FacilityRepository facilityRepository,
                           AdminRepository adminRepository) {
        this.roomRepository = roomRepository;
        this.facilityRepository = facilityRepository;
        this.adminRepository = adminRepository;
    }

    @Override
    public Room createRoom(Facility facility, Admin admin, String roomName, Integer roomCapacity) {
        if (facility != null && admin != null && roomName != null && roomCapacity != null) {

            Room room = new Room();
            room.setFacilityId(facility);
            room.setAdminId(admin);
            room.setRoomName(roomName);
            room.setRoomCapacity(roomCapacity);

            return roomRepository.save(room);
        } else {
            throw new InvalidRequestException("유효하지 않은 강의실 정보입니다.");
        }
    }

    @Override
    public Room getRoomById(Long roomId){
        return roomRepository.findById(roomId)
                .orElseThrow(() -> new NotFoundException("존재하지 않는 강의실입니다."));
    }
    @Override
    public List<Room> getAllRooms(){
        return roomRepository.findAll();
    }

    @Override
    public Room updateRoom(Room room){
        Room existingRoom = getRoomById(room.getRoomId());
        existingRoom.setRoomName(room.getRoomName());
        existingRoom.setRoomCapacity(room.getRoomCapacity());
        Room updatedRoom = roomRepository.save(existingRoom);
        return  updatedRoom;
    }

    @Override
    public void deleteRoom(Long roomId){
        roomRepository.delete(getRoomById(roomId));
    }
}
