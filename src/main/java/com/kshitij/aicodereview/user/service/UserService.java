package com.kshitij.aicodereview.user.service;

import com.kshitij.aicodereview.auth.service.AuthService;
import com.kshitij.aicodereview.common.exception.EmailAlreadyExistsException;
import com.kshitij.aicodereview.common.exception.UserNotFoundException;
import com.kshitij.aicodereview.user.dto.UpdateProfileRequest;
import com.kshitij.aicodereview.user.dto.UserResponse;
import com.kshitij.aicodereview.user.entity.User;
import com.kshitij.aicodereview.user.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository users;

    public UserService(UserRepository users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public UserResponse getProfile(java.util.UUID userId) {
        return UserResponse.from(findUser(userId));
    }

    @Transactional
    public UserResponse updateProfile(java.util.UUID userId, UpdateProfileRequest request) {
        User user = findUser(userId);
        String email = AuthService.normalizeEmail(request.email());
        if (!email.equals(user.getEmail()) && users.existsByEmail(email)) {
            throw new EmailAlreadyExistsException();
        }
        user.updateProfile(request.name().strip(), email);
        try {
            return UserResponse.from(users.saveAndFlush(user));
        } catch (DataIntegrityViolationException exception) {
            throw new EmailAlreadyExistsException();
        }
    }

    private User findUser(java.util.UUID userId) {
        return users.findById(userId).orElseThrow(UserNotFoundException::new);
    }
}
