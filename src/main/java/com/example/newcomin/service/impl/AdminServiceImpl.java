package com.example.newcomin.service.impl;

import com.example.newcomin.entity.Admin;
import com.example.newcomin.entity.User;
import com.example.newcomin.exception.NotFoundException;
import com.example.newcomin.repository.AdminRepository;
import com.example.newcomin.repository.UserRepository;
import com.example.newcomin.service.AdminService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class AdminServiceImpl implements AdminService {

    private final AdminRepository adminRepository;
    private final UserRepository userRepository; // UserRepository 주입 추가

    @Autowired
    public AdminServiceImpl(AdminRepository adminRepository,
                            UserRepository userRepository) {
        this.adminRepository = adminRepository;
        this.userRepository = userRepository; // UserRepository 주입
    }

    @Override
    public Admin createAdmin(Long userId) {
        Admin admin = new Admin();
        admin.setUserId(findUser(userId));
        return adminRepository.save(admin);
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("존재하지 않는 사용자입니다."));
    }

    @Override
    public Admin getAdminById(Long adminId){
        return adminRepository.findById(adminId)
                .orElseThrow(() -> new NotFoundException("존재하지 않는 관리자입니다."));
    }
    @Override
    public List<Admin> getAllAdmins(){
        return adminRepository.findAll();
    }

    @Override
    public Admin updateAdmin(Long adminId, Long userId){
        Admin existingAdmin = getAdminById(adminId);
        existingAdmin.setUserId(findUser(userId));
        Admin updatedAdmin = adminRepository.save(existingAdmin);
        return updatedAdmin;
    }

    @Override
    public void deleteAdmin(Long adminId){
        adminRepository.delete(getAdminById(adminId));
    }
}