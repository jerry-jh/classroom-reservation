package com.example.newcomin.service;

import com.example.newcomin.entity.Admin;
import java.util.List;

public interface AdminService {

    Admin createAdmin(Long userId);

    Admin getAdminById(Long adminId);

    List<Admin> getAllAdmins();

    Admin updateAdmin(Long adminId, Long userId);

    void deleteAdmin(Long adminId);
}
