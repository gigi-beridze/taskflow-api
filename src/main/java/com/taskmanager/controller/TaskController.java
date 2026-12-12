package com.taskmanager.controller;

import com.taskmanager.dto.TaskCreateRequest;
import com.taskmanager.dto.TaskResponse;
import com.taskmanager.dto.TaskUpdateRequest;
import com.taskmanager.entity.Priority;
import com.taskmanager.entity.TaskStatus;
import com.taskmanager.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    // ---------- Tasks inside a project ----------

    @PostMapping("/projects/{projectId}/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse create(@PathVariable Long projectId, @Valid @RequestBody TaskCreateRequest request) {
        return taskService.create(projectId, request);
    }

    @GetMapping("/projects/{projectId}/tasks")
    public List<TaskResponse> getByProject(@PathVariable Long projectId) {
        return taskService.getByProject(projectId);
    }

    // ---------- Tasks ----------

    /**
     * Filtering - every query parameter is optional:
     *   GET /api/tasks
     *   GET /api/tasks?projectId=1
     *   GET /api/tasks?assigneeId=2
     *   GET /api/tasks?projectId=1&assigneeId=2
     *   GET /api/tasks?projectId=1&status=IN_PROGRESS&priority=HIGH
     * (Express analogy: req.query.projectId)
     */
    @GetMapping("/tasks")
    public List<TaskResponse> search(@RequestParam(required = false) Long projectId,
                                     @RequestParam(required = false) Long assigneeId,
                                     @RequestParam(required = false) TaskStatus status,
                                     @RequestParam(required = false) Priority priority) {
        return taskService.search(projectId, assigneeId, status, priority);
    }

    @GetMapping("/tasks/{id}")
    public TaskResponse getById(@PathVariable Long id) {
        return taskService.getById(id);
    }

    @PutMapping("/tasks/{id}")
    public TaskResponse update(@PathVariable Long id, @Valid @RequestBody TaskUpdateRequest request) {
        return taskService.update(id, request);
    }

    @DeleteMapping("/tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        taskService.delete(id);
    }

    // ---------- Assignment & status ----------

    /** PUT /api/tasks/5/assign/2 - user 2 must be a member of the task's project. */
    @PutMapping("/tasks/{taskId}/assign/{userId}")
    public TaskResponse assign(@PathVariable Long taskId, @PathVariable Long userId) {
        return taskService.assign(taskId, userId);
    }

    @DeleteMapping("/tasks/{taskId}/assign")
    public TaskResponse unassign(@PathVariable Long taskId) {
        return taskService.unassign(taskId);
    }

    /**
     * PUT /api/tasks/5/status?value=DONE
     * Spring converts "DONE" to TaskStatus.DONE automatically; an unknown value
     * (e.g. ?value=FINISHED) fails conversion and GlobalExceptionHandler returns 400.
     */
    @PutMapping("/tasks/{taskId}/status")
    public TaskResponse changeStatus(@PathVariable Long taskId, @RequestParam("value") TaskStatus value) {
        return taskService.changeStatus(taskId, value);
    }
}
