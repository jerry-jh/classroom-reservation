package com.example.newcomin.service;

import com.example.newcomin.security.LoginUser;
import com.example.newcomin.entity.User;
import java.util.List;


public interface UserService {

    User createUser(String userEmail, String userName, String password);

    User getUserById(Long uesrId);

    List<User> getAllUsers();

    User updateUser(User user, LoginUser loginUser);

    void deleteUser(Long userId);
}
