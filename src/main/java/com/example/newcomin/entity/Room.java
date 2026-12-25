package com.example.newcomin.entity;

import jakarta.persistence.*;
import java.io.Serializable;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
// 여러 건이 필요하면 하나씩 조회하지 않고 100건씩 in으로 묶어서 가져온다.
@BatchSize(size = 100)
@Entity
@Table(name = "rooms")
public class Room implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long roomId;

    @Column(nullable = false)
    private String roomName;

    @Column(nullable = false)
    private Integer roomCapacity;

    @ManyToOne
    @JoinColumn(name = "adminId", nullable = true)
    private Admin adminId;

    @ManyToOne
    @JoinColumn(name = "facilityId")
    private Facility facilityId;
}