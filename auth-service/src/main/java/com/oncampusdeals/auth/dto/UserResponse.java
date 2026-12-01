package com.oncampusdeals.auth.dto;

import java.util.UUID;

import com.oncampusdeals.auth.entity.User;

public record UserResponse(UUID userId, String name, String email, String role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getUserId(), user.getName(), user.getEmail(), user.getRole());
    }
}
