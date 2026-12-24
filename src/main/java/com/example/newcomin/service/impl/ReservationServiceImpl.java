package com.example.newcomin.service.impl;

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
    public void deleteReservation(Long reservationId) {
        reservationRepository.delete(findReservation(reservationId));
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

    @Override
    @Scheduled(cron = "0 * * * * *")
    public void updateReservationStatus() {
        List<Reservation> reservations = reservationRepository.findAll();
        LocalDateTime now = LocalDateTime.now();

        for (Reservation reservation : reservations) {
            if (now.isAfter(reservation.getStartTime()) && now.isBefore(reservation.getEndTime())) {
                reservation.setReservationStatus(ReservationStatus.IN_USE);
            } else if (now.isBefore(reservation.getStartTime())) {
                reservation.setReservationStatus(ReservationStatus.RESERVED);
            } else if (now.isAfter(reservation.getEndTime())) {
                reservation.setReservationStatus(ReservationStatus.AVAILABLE);
            }
        }
        reservationRepository.saveAll(reservations); // 변경된 예약 상태를 저장
    }
}
