package com.taskmanager.dto;

import com.taskmanager.entity.Project;

import java.util.Comparator;
import java.util.List;

public record ProjectResponse(Long id, String name, String description, List<UserResponse> members) {

    public static ProjectResponse from(Project project) {
        List<UserResponse> members = project.getMembers().stream()
                .sorted(Comparator.comparing(u -> u.getId()))
                .map(UserResponse::from)
                .toList();
        return new ProjectResponse(project.getId(), project.getName(), project.getDescription(), members);
    }
}
