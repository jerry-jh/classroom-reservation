package com.example.newcomin.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "reservations")
public class Reservation implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long reservationId;

    @Enumerated(EnumType.STRING)
    @Column (nullable = true)
    private ReservationStatus reservationStatus;

    @Column(nullable = false)
    private LocalDateTime startTime;

    @Column(nullable = false)
    private LocalDateTime endTime;

    @Column(nullable = false)
    private LocalDate reservationDate;

    // 동반자를 예약마다 따로 조회하지 않고, 예약 100건씩 in으로 묶어서 가져온다.
    @BatchSize(size = 100)
    @ElementCollection
    @JoinTable(name = "reservation_companions",
            joinColumns = @JoinColumn(name = "reservationId"))
    @Column(name = "userId")
    private List<Long> companions;

    @ManyToOne
    @JoinColumn(name = "roomId")
    private Room roomId;

    @ManyToOne
    @JoinColumn(name = "userId")
    private User userId;
}