package com.kshitij.aicodereview.user.dto;

import com.kshitij.aicodereview.user.entity.User;
import java.time.Instant;
import java.util.UUID;

public record UserResponse(UUID id, String name, String email, String role, Instant createdAt, Instant updatedAt) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(), user.getName(), user.getEmail(), user.getRole().name(),
                user.getCreatedAt(), user.getUpdatedAt());
    }
}
