package com.taskmanager.dto;

import com.taskmanager.entity.User;

/**
 * What the API returns for a user. Keeping it separate from the entity means
 * the database model can change without changing the public JSON
 * (Laravel analogy: an API Resource class).
 */
public record UserResponse(Long id, String name, String email) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail());
    }
}
