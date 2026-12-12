package com.taskmanager.service;

import com.taskmanager.dto.TaskCreateRequest;
import com.taskmanager.dto.TaskResponse;
import com.taskmanager.dto.TaskUpdateRequest;
import com.taskmanager.entity.*;
import com.taskmanager.exception.BadRequestException;
import com.taskmanager.exception.ResourceNotFoundException;
import com.taskmanager.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Business rules for tasks.
 * Methods run inside a transaction, so lazy relations (project, assignee) can be read
 * while building the response DTO.
 */
@Service
@Transactional(readOnly = true)
public class TaskService {

    private final TaskRepository taskRepository;
    private final ProjectService projectService;
    private final UserService userService;

    public TaskService(TaskRepository taskRepository, ProjectService projectService, UserService userService) {
        this.taskRepository = taskRepository;
        this.projectService = projectService;
        this.userService = userService;
    }

    /** GET /api/tasks?projectId=&assigneeId=&status=&priority= (all optional). */
    public List<TaskResponse> search(Long projectId, Long assigneeId, TaskStatus status, Priority priority) {
        return taskRepository.search(projectId, assigneeId, status, priority)
                .stream().map(TaskResponse::from).toList();
    }

    /** GET /api/projects/{projectId}/tasks - 404 if the project does not exist. */
    public List<TaskResponse> getByProject(Long projectId) {
        projectService.findProject(projectId);
        return search(projectId, null, null, null);
    }

    public TaskResponse getById(Long id) {
        return TaskResponse.from(findTask(id));
    }

    @Transactional
    public TaskResponse create(Long projectId, TaskCreateRequest request) {
        Project project = projectService.findProject(projectId);

        Task task = new Task();
        task.setTitle(request.title().trim());
        task.setDescription(request.description());
        task.setPriority(request.priority());
        task.setStatus(TaskStatus.TODO);
        task.setProject(project);

        if (request.assigneeId() != null) {
            task.setAssignee(requireMember(project, request.assigneeId()));
        }
        return TaskResponse.from(taskRepository.save(task));
    }

    @Transactional
    public TaskResponse update(Long id, TaskUpdateRequest request) {
        Task task = findTask(id);
        task.setTitle(request.title().trim());
        task.setDescription(request.description());
        task.setPriority(request.priority());
        if (request.status() != null) {
            task.setStatus(request.status());
        }
        return toFlushedResponse(task);
    }

    @Transactional
    public void delete(Long id) {
        taskRepository.delete(findTask(id));
    }

    /**
     * PUT /api/tasks/{taskId}/assign/{userId}
     * Rule: the user must be a member of the task's project, otherwise 400.
     */
    @Transactional
    public TaskResponse assign(Long taskId, Long userId) {
        Task task = findTask(taskId);
        task.setAssignee(requireMember(task.getProject(), userId));
        return toFlushedResponse(task);
    }

    /** DELETE /api/tasks/{taskId}/assign - removes the assignee. */
    @Transactional
    public TaskResponse unassign(Long taskId) {
        Task task = findTask(taskId);
        task.setAssignee(null);
        return toFlushedResponse(task);
    }

    /** PUT /api/tasks/{taskId}/status?value=DONE */
    @Transactional
    public TaskResponse changeStatus(Long taskId, TaskStatus status) {
        Task task = findTask(taskId);
        task.setStatus(status);
        return toFlushedResponse(task);
    }

    /** Writes pending changes to MySQL now, so @UpdateTimestamp (updatedAt) is filled in the response. */
    private TaskResponse toFlushedResponse(Task task) {
        return TaskResponse.from(taskRepository.saveAndFlush(task));
    }

    private Task findTask(Long id) {
        return taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task", id));
    }

    /** 404 if the user does not exist, 400 if they exist but are not on the project's team. */
    private User requireMember(Project project, Long userId) {
        User user = userService.findUser(userId);
        if (!project.hasMember(userId)) {
            throw new BadRequestException(
                    "User " + userId + " is not a member of project " + project.getId()
                            + ". Add them first: POST /api/projects/" + project.getId() + "/members/" + userId);
        }
        return user;
    }
}
