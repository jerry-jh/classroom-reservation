package com.example.newcomin.controller;

import com.example.newcomin.dto.AdminResponse;
import com.example.newcomin.dto.AdminUpdateRequest;
import com.example.newcomin.dto.UserIdRequest;
import com.example.newcomin.service.AdminService;
import com.example.newcomin.entity.Admin;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@AllArgsConstructor
@RequestMapping("api/admins")
public class AdminController {
    private AdminService adminService;

    // 등록
    @PostMapping
    public ResponseEntity<AdminResponse> createAdmin(@Valid @RequestBody UserIdRequest request) {
        Admin savedAdmin = adminService.createAdmin(request.userId());
        return new ResponseEntity<>(AdminResponse.from(savedAdmin), HttpStatus.CREATED);
    }

    // 조회
    @GetMapping("/{adminId}")
    public ResponseEntity<AdminResponse> getAdminById(@PathVariable("adminId") Long adminId){
        Admin admin = adminService.getAdminById(adminId);
        return new ResponseEntity<>(AdminResponse.from(admin), HttpStatus.OK);
    }
    @GetMapping
    public ResponseEntity<List<AdminResponse>> getAllAdmins(){
        List<Admin> admins = adminService.getAllAdmins();
        return new ResponseEntity<>(admins.stream().map(AdminResponse::from).toList(), HttpStatus.OK);
    }

    // 수정
    @PutMapping("/{adminId}")
    public ResponseEntity<AdminResponse> updateAdmin(@PathVariable("adminId") Long adminId,
                                           @Valid @RequestBody AdminUpdateRequest request){
        Admin updatedAdmin = adminService.updateAdmin(adminId, request.userId().userId());
        return new ResponseEntity<>(AdminResponse.from(updatedAdmin), HttpStatus.OK);
    }

    // 삭제
    @DeleteMapping("/{adminId}")
    public  ResponseEntity<String> deleteAdmin(@PathVariable("adminId") Long adminId){
        adminService.deleteAdmin((adminId));
        return new ResponseEntity<>("관리자 정보를 삭제했습니다.", HttpStatus.OK);
    }

}