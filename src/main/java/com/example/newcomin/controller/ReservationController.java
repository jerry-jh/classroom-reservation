package com.example.newcomin.controller;

import com.example.newcomin.dto.ReservationCreateRequest;
import com.example.newcomin.dto.ReservationCreateResponse;
import com.example.newcomin.dto.ReservationResponse;
import com.example.newcomin.entity.Reservation;
import com.example.newcomin.entity.ReservationStatus;
import com.example.newcomin.entity.Room;
import com.example.newcomin.entity.User;
import com.example.newcomin.service.UserService;
import com.example.newcomin.service.ReservationService;
import com.example.newcomin.service.RoomService;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.example.newcomin.exception.ReservationConflictException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;


@RestController
@AllArgsConstructor
@RequestMapping("api/reservations")
public class ReservationController {

    private final ReservationService reservationService;
    private RoomService roomService;
    private UserService userService;

    // 예약 정보 등록
    @PostMapping
    public ResponseEntity<ReservationCreateResponse> createReservation(
            @Valid @RequestBody ReservationCreateRequest request) {
        // 아래 조회들은 예약 트랜잭션이 시작되기 전에 끝난다.
        // createReservation 트랜잭션의 첫 쿼리는 강의실 잠금이어야 하므로, 이 메서드에 @Transactional을 붙이면 안 된다.
        User user = userService.getUserById(request.userId().userId());
        Room room = roomService.getRoomById(request.roomId().roomId());
        for (Long companionId : request.companions()) {
            userService.getUserById(companionId); // 없는 사용자면 예외
        }

        Reservation savedReservation = reservationService.createReservation(
                user, request.companions(), room, decideStatus(request.startTime(), request.endTime()),
                request.startTime(), request.endTime(), request.reservationDate());
        return new ResponseEntity<>(ReservationCreateResponse.from(savedReservation), HttpStatus.CREATED);
    }

    // 예약 상태 판단
    private ReservationStatus decideStatus(LocalDateTime startTime, LocalDateTime endTime) {
        LocalDateTime now = LocalDateTime.now();
        if (now.isAfter(startTime) && now.isBefore(endTime)) {
            return ReservationStatus.IN_USE;
        } else if (now.isBefore(startTime)) {
            return ReservationStatus.RESERVED;
        }
        return ReservationStatus.AVAILABLE;
    }

    // 모든 예약 조회
    @GetMapping
    public ResponseEntity<List<ReservationResponse>> getAllReservations() {
        List<ReservationResponse> reservations = reservationService.getAllReservations();
        return ResponseEntity.ok(reservations);
    }


    // 예약 아이디로 조회
    @GetMapping("/{reservationId}")
    public ResponseEntity<Optional<ReservationResponse>> getReservationById(@PathVariable Long reservationId) {
        Optional<ReservationResponse> reservation = reservationService.getReservationById(reservationId);
        if (reservation.isPresent()) {
            return ResponseEntity.ok(reservation);
        } else {
            return ResponseEntity.notFound().build();
        }
    }


    // 특정 사용자의 예약 조회
    @GetMapping("user/{userId}")
    public ResponseEntity<List<ReservationResponse>> getUserReservations(@PathVariable Long userId) {
        User user = new User();
        user.setUserId(userId);
        List<ReservationResponse> userReservations = reservationService.getUserReservations(user);
        return ResponseEntity.ok(userReservations);
    }

    // 특정 방의 예약 조회
    @GetMapping("room/{roomId}")
    public ResponseEntity<List<ReservationResponse>> getReservationsByRoom(@PathVariable Long roomId) {
        Room room = new Room();
        room.setRoomId(roomId);
        List<ReservationResponse> roomReservations = reservationService.getReservationsByRoom(room);
        return ResponseEntity.ok(roomReservations);
    }

    // 삭제
    @DeleteMapping("/{reservationId}")
    public ResponseEntity<String> deleteReservation(@PathVariable("reservationId") Long reservationId) {
        reservationService.deleteReservation(reservationId);
        return ResponseEntity.ok("예약 정보를 삭제했습니다.");
    }

    // 같은 시간대 중복 예약 → 409 Conflict
    @ExceptionHandler(ReservationConflictException.class)
    public ResponseEntity<String> handleConflict(ReservationConflictException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(e.getMessage());
    }

    // 잘못된 시간 범위 등 → 400 Bad Request
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleBadRequest(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(e.getMessage());
    }
}
