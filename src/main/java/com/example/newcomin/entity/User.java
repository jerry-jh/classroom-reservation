package com.example.newcomin.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.io.Serializable;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
// 여러 건이 필요하면 하나씩 조회하지 않고 100건씩 in으로 묶어서 가져온다.
@BatchSize(size = 100)
@Entity
@Table(name = "users")

public class User implements Serializable{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long userId;

    @Column(nullable = false, unique = true)
    private String userEmail;

    // BCrypt로 바꾼 값만 넣는다. 로그인 기능이 생기기 전에 만든 회원은 null이고 로그인할 수 없다.
    @JsonIgnore
    private String password;

    @Column(nullable = false)
    private String userName;

    @Column(nullable = false)
    private String userRole;

    @OneToMany(mappedBy = "userId")
    @JsonIgnore
    private List<Admin> admins;
}