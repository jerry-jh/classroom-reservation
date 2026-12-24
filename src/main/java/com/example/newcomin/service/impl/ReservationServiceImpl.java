package com.example.newcomin.service.impl;

import com.example.newcomin.security.LoginUser;
import com.example.newcomin.entity.*;
import com.example.newcomin.entity.User;
import com.example.newcomin.entity.Room;
import com.example.newcomin.entity.Reservation;
import com.example.newcomin.dto.ReservationResponse;
import com.example.newcomin.repository.ReservationRepository;
import com.example.newcomin.repository.RoomRepository;
import com.example.newcomin.repository.UserRepository;
import com.example.newcomin.service.ReservationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.example.newcomin.exception.InvalidRequestException;
import com.example.newcomin.exception.NotFoundException;
import com.example.newcomin.exception.ReservationConflictException;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;


@EnableScheduling
@Service
public class ReservationServiceImpl implements ReservationService {

    private final ReservationRepository reservationRepository;
    private final UserRepository userRepository;
    private final RoomRepository roomRepository;

    @Autowired
    public ReservationServiceImpl(ReservationRepository reservationRepository,
                                  UserRepository userRepository,
                                  RoomRepository roomRepository) {
        this.reservationRepository = reservationRepository;
        this.userRepository = userRepository;
        this.roomRepository =roomRepository;
    }

    @Override
    @Transactional
    public Reservation createReservation(User user, List<Long> companions, Room room, ReservationStatus reservationStatus,
                                         LocalDateTime startTime, LocalDateTime endTime, LocalDate reservationDate) {
        if (user == null || room == null || room.getRoomId() == null || startTime == null
                || endTime == null || reservationDate == null) {
            throw new InvalidRequestException("유효하지 않은 예약 정보입니다.");
        }
        if (!startTime.isBefore(endTime)) {
            throw new InvalidRequestException("종료 시각은 시작 시각보다 뒤여야 합니다.");
        }

        // 1) 강의실 행을 잠근다. 같은 강의실 예약 요청은 앞 트랜잭션이 커밋/롤백할 때까지 여기서 기다린다.
        Room lockedRoom = roomRepository.findByIdForUpdate(room.getRoomId())
                .orElseThrow(() -> new NotFoundException("존재하지 않는 강의실입니다."));

        // 2) 잠근 상태에서 겹치는 예약을 확인한다. 확인과 저장 사이에 다른 요청이 끼어들 수 없다.
        if (reservationRepository.existsOverlapping(lockedRoom.getRoomId(), startTime, endTime)) {
            throw new ReservationConflictException("이미 예약된 시간대입니다.");
        }

        // 3) 저장
        Reservation reservation = new Reservation();
        reservation.setUserId(user);
        reservation.setCompanions(companions); // companions 설정
        reservation.setRoomId(lockedRoom);
        reservation.setReservationStatus(reservationStatus);
        reservation.setStartTime(startTime);
        reservation.setEndTime(endTime);
        reservation.setReservationDate(reservationDate);
        return reservationRepository.save(reservation);
    }

    @Override
    public List<ReservationResponse> getAllReservations() {
        List<Reservation> reservations = reservationRepository.findAll();
        return reservations.stream()
                .map(ReservationResponse::from)
                .collect(Collectors.toList());
    }

    @Override
    public ReservationResponse getReservationById(Long reservationId) {
        return ReservationResponse.from(findReservation(reservationId));
    }

    private Reservation findReservation(Long reservationId) {
        return reservationRepository.findById(reservationId)
                .orElseThrow(() -> new NotFoundException("존재하지 않는 예약입니다."));
    }

    @Override
    public void deleteReservation(Long reservationId, LoginUser loginUser) {
        Reservation reservation = findReservation(reservationId);
        loginUser.requireSelfOrAdmin(reservation.getUserId());
        reservationRepository.delete(reservation);
    }

    @Override
    public List<ReservationResponse> getUserReservations(User user) {
        List<Reservation> reservation = reservationRepository.findByUserId(user);
        return reservation.stream()
                .map(ReservationResponse::from)
                .collect(Collectors.toList());
    }

    @Override
    public List<ReservationResponse> getReservationsByRoom(Room room) {
        List<Reservation> reservation =  reservationRepository.findByRoomId(room);
        return reservation.stream()
                .map(ReservationResponse::from)
                .collect(Collectors.toList());

    }

    // 예약을 읽어 와서 다시 저장하지 않고, 상태가 틀린 행만 UPDATE로 바꾼다.
    // 읽기와 저장 사이에 취소된 예약을 다시 INSERT하는 일이 없고, 예약이 늘어도 SQL은 3개다.
    // 일부러 @Transactional을 붙이지 않았다. UPDATE마다 바로 커밋해서 행 잠금을 짧게 잡는다.
    // 중간에 실패해도 다음 1분에 남은 것이 바로잡힌다.
    @Override
    @Scheduled(cron = "0 * * * * *")
    public void updateReservationStatus() {
        LocalDateTime now = LocalDateTime.now();
        reservationRepository.markReserved(now);
        reservationRepository.markInUse(now);
        reservationRepository.markAvailable(now);
    }
}
