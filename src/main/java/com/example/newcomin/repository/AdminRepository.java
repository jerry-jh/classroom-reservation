package com.example.newcomin.repository;


import com.example.newcomin.entity.Admin;
import com.example.newcomin.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AdminRepository extends JpaRepository<Admin, Long> {
    boolean existsByUserId(User user);
}
