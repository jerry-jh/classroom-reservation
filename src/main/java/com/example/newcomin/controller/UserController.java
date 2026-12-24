package com.example.newcomin.controller;

import com.example.newcomin.dto.UserRequest;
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

    // 등록
    @PostMapping
    public ResponseEntity<UserResponse> createUser(@Valid @RequestBody UserRequest request){
        User savedUser = userService.createUser(request.toEntity());
        return new ResponseEntity<>(UserResponse.from(savedUser), HttpStatus.CREATED);
    }

    // 조회
    @GetMapping("/{userId}")
    public ResponseEntity<UserResponse> getUserById(@PathVariable("userId") Long userId){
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
                                           @Valid @RequestBody UserRequest request){
        User user = request.toEntity();
        user.setUserId(userId);
        User updatedUser = userService.updateUser(user);
        return new ResponseEntity<>(UserResponse.from(updatedUser), HttpStatus.OK);
    }

    // 삭제
    @DeleteMapping("/{userId}")
    public  ResponseEntity<String> deleteUser(@PathVariable("userId") Long userId){
        userService.deleteUser((userId));
        return new ResponseEntity<>("회원 정보를 삭제했습니다.", HttpStatus.OK);
    }
}
