package com.taskmanager.dto;

import com.taskmanager.entity.Priority;
import com.taskmanager.entity.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of PUT /api/tasks/{id}.
 * Assignment is changed only through PUT /api/tasks/{id}/assign/{userId}, so it is not here.
 * status is optional: if omitted, the current status is kept.
 */
public record TaskUpdateRequest(
        @NotBlank(message = "title is required")
        @Size(max = 200, message = "title must be at most 200 characters")
        String title,

        @Size(max = 2000, message = "description must be at most 2000 characters")
        String description,

        @NotNull(message = "priority is required (HIGH, MEDIUM or LOW)")
        Priority priority,

        TaskStatus status
) {
}
