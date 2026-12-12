package com.taskmanager.dto;

import com.taskmanager.entity.Priority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/projects/{projectId}/tasks.
 * New tasks always start with status TODO. assigneeId is optional.
 */
public record TaskCreateRequest(
        @NotBlank(message = "title is required")
        @Size(max = 200, message = "title must be at most 200 characters")
        String title,

        @Size(max = 2000, message = "description must be at most 2000 characters")
        String description,

        @NotNull(message = "priority is required (HIGH, MEDIUM or LOW)")
        Priority priority,

        Long assigneeId
) {
}
