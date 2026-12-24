package com.example.newcomin.service.impl;

import com.example.newcomin.security.LoginUser;
import com.example.newcomin.exception.DuplicateEmailException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.example.newcomin.entity.User;
import com.example.newcomin.exception.NotFoundException;
import com.example.newcomin.repository.UserRepository;
import com.example.newcomin.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class UserServiceImpl implements UserService {

    // 가입한 사람은 모두 학생으로 시작한다. 다른 역할은 관리자가 바꿔 준다.
    private static final String DEFAULT_ROLE = "STUDENT";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Autowired
    public UserServiceImpl(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public User createUser(String userEmail, String userName, String password){
        requireUnusedEmail(userEmail, null);
        User user = new User();
        user.setUserEmail(userEmail);
        user.setUserName(userName);
        user.setUserRole(DEFAULT_ROLE);
        user.setPassword(passwordEncoder.encode(password));
        return userRepository.save(user);
    }

    // 동시에 같은 이메일로 가입하면 이 검사를 둘 다 통과할 수 있지만, DB의 unique 제약이 하나를 막는다.
    private void requireUnusedEmail(String userEmail, Long myId) {
        userRepository.findByUserEmail(userEmail)
                .filter(other -> !other.getUserId().equals(myId))
                .ifPresent(other -> { throw new DuplicateEmailException(); });
    }

    @Override
        public User getUserById(Long userId){
            return userRepository.findById(userId)
                    .orElseThrow(() -> new NotFoundException("존재하지 않는 사용자입니다."));
        }
        @Override
        public List<User> getAllUsers(){
            return userRepository.findAll();
        }

    @Override
    public User updateUser(User user, LoginUser loginUser){
        loginUser.requireSelfOrAdmin(user.getUserId());
        User existingUser = getUserById(user.getUserId());
        if (!loginUser.isAdmin() && !existingUser.getUserRole().equals(user.getUserRole())) {
            throw new AccessDeniedException("역할은 관리자만 바꿀 수 있습니다.");
        }
        requireUnusedEmail(user.getUserEmail(), existingUser.getUserId());
        existingUser.setUserEmail(user.getUserEmail());
        existingUser.setUserName(user.getUserName());
        existingUser.setUserRole(user.getUserRole());
        User updatedUser = userRepository.save(existingUser);
        return  updatedUser;
    }

    @Override
    public void deleteUser(Long userId){
        userRepository.delete(getUserById(userId));
    }
}
