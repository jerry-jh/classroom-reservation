package com.example.newcomin.controller;

import com.example.newcomin.security.LoginUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.example.newcomin.dto.MeResponse;
import com.example.newcomin.dto.UserCreateRequest;
import com.example.newcomin.dto.UserUpdateRequest;
import com.example.newcomin.dto.UserResponse;
import com.example.newcomin.service.UserService;
import com.example.newcomin.entity.User;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@AllArgsConstructor
@RequestMapping("api/users")
public class UserController {

    private UserService userService;

    // 회원가입
    @PostMapping
    public ResponseEntity<UserResponse> createUser(@Valid @RequestBody UserCreateRequest request){
        User savedUser = userService.createUser(request.userEmail(), request.userName(), request.password());
        return new ResponseEntity<>(UserResponse.from(savedUser), HttpStatus.CREATED);
    }

    // 로그인한 내 정보
    @GetMapping("/me")
    public ResponseEntity<MeResponse> getMe(@AuthenticationPrincipal LoginUser loginUser){
        User user = userService.getUserById(loginUser.getUserId());
        return ResponseEntity.ok(MeResponse.from(user, loginUser.isAdmin()));
    }

    // 조회 (본인이나 관리자만)
    @GetMapping("/{userId}")
    public ResponseEntity<UserResponse> getUserById(@PathVariable("userId") Long userId,
                                                    @AuthenticationPrincipal LoginUser loginUser){
        loginUser.requireSelfOrAdmin(userId);
        User user = userService.getUserById(userId);
        return new ResponseEntity<>(UserResponse.from(user), HttpStatus.OK);
    }
    @GetMapping
    public ResponseEntity<List<UserResponse>> getAllUsers(){
        List<User> users = userService.getAllUsers();
        return new ResponseEntity<>(users.stream().map(UserResponse::from).toList(), HttpStatus.OK);
    }

    // 수정
    @PutMapping("/{userId}")
    public ResponseEntity<UserResponse> updateUser(@PathVariable("userId") Long userId,
                                           @Valid @RequestBody UserUpdateRequest request,
                                           @AuthenticationPrincipal LoginUser loginUser){
        User user = request.toEntity();
        user.setUserId(userId);
        User updatedUser = userService.updateUser(user, loginUser);
        return new ResponseEntity<>(UserResponse.from(updatedUser), HttpStatus.OK);
    }

    // 삭제
    @DeleteMapping("/{userId}")
    public  ResponseEntity<String> deleteUser(@PathVariable("userId") Long userId,
                                              @AuthenticationPrincipal LoginUser loginUser){
        loginUser.requireSelfOrAdmin(userId);
        userService.deleteUser((userId));
        return new ResponseEntity<>("회원 정보를 삭제했습니다.", HttpStatus.OK);
    }
}
