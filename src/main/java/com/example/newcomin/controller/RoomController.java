package com.example.newcomin.controller;

import com.example.newcomin.dto.RoomCreateRequest;
import com.example.newcomin.dto.RoomResponse;
import com.example.newcomin.dto.RoomUpdateRequest;
import com.example.newcomin.service.FacilityService;
import com.example.newcomin.service.AdminService;
import com.example.newcomin.service.RoomService;
import com.example.newcomin.entity.Facility;
import com.example.newcomin.entity.Admin;
import com.example.newcomin.entity.Room;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@AllArgsConstructor
@RequestMapping("api/rooms")
public class RoomController {
    private RoomService roomService;
    private FacilityService facilityService;
    private AdminService adminService;

    // 등록
    @PostMapping
    public ResponseEntity<RoomResponse> createRoom(@Valid @RequestBody RoomCreateRequest request) {
        Facility facility = facilityService.getFacilityById(request.facilityId().facilityId());
        Admin admin = request.adminId() == null ? null
                : adminService.getAdminById(request.adminId().adminId());
        Room savedRoom = roomService.createRoom(facility, admin, request.roomName(), request.roomCapacity());
        return new ResponseEntity<>(RoomResponse.from(savedRoom), HttpStatus.CREATED);
    }

    // 조회
    @GetMapping("/{roomId}")
    public ResponseEntity<RoomResponse> getRoomById(@PathVariable("roomId") Long roomId){
        Room room = roomService.getRoomById(roomId);
        return new ResponseEntity<>(RoomResponse.from(room), HttpStatus.OK);
    }

    @GetMapping
    public ResponseEntity<List<RoomResponse>> getAllRooms(){
        List<Room> rooms = roomService.getAllRooms();
        return new ResponseEntity<>(rooms.stream().map(RoomResponse::from).toList(), HttpStatus.OK);
    }

    // 수정
    @PutMapping("/{roomId}")
    public ResponseEntity<RoomResponse> updateRoom(@PathVariable("roomId") Long roomId,
                                           @Valid @RequestBody RoomUpdateRequest request){
        Room room = new Room();
        room.setRoomId(roomId);
        room.setRoomName(request.roomName());
        room.setRoomCapacity(request.roomCapacity());
        Room updatedRoom = roomService.updateRoom(room);
        return new ResponseEntity<>(RoomResponse.from(updatedRoom), HttpStatus.OK);
    }

    // 삭제
    @DeleteMapping("/{roomId}")
    public  ResponseEntity<String> deleteRoom(@PathVariable("roomId") Long roomId){
        roomService.deleteRoom(roomId);
        return new ResponseEntity<>("객실 정보를 삭제했습니다.", HttpStatus.OK);
    }

}
