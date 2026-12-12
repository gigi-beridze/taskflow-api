package com.taskmanager.service;

import com.taskmanager.dto.ProjectRequest;
import com.taskmanager.dto.ProjectResponse;
import com.taskmanager.dto.UserResponse;
import com.taskmanager.entity.Project;
import com.taskmanager.entity.User;
import com.taskmanager.exception.BadRequestException;
import com.taskmanager.exception.ResourceNotFoundException;
import com.taskmanager.repository.ProjectRepository;
import com.taskmanager.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final UserService userService;

    public ProjectService(ProjectRepository projectRepository, TaskRepository taskRepository,
                          UserService userService) {
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.userService = userService;
    }

    public List<ProjectResponse> getAll() {
        return projectRepository.findAll().stream().map(ProjectResponse::from).toList();
    }

    public ProjectResponse getById(Long id) {
        return ProjectResponse.from(findProject(id));
    }

    @Transactional
    public ProjectResponse create(ProjectRequest request) {
        Project project = new Project(request.name().trim(), request.description());
        return ProjectResponse.from(projectRepository.save(project));
    }

    @Transactional
    public ProjectResponse update(Long id, ProjectRequest request) {
        Project project = findProject(id);
        project.setName(request.name().trim());
        project.setDescription(request.description());
        return ProjectResponse.from(project);
    }

    @Transactional
    public void delete(Long id) {
        Project project = findProject(id);
        // A project owns its tasks: delete them first (tasks.project_id is a required FK).
        taskRepository.deleteAll(taskRepository.findAllByProjectId(id));
        projectRepository.delete(project); // rows in project_members are removed by JPA
    }

    // ---------- Team members ----------

    public List<UserResponse> getMembers(Long projectId) {
        return ProjectResponse.from(findProject(projectId)).members();
    }

    @Transactional
    public ProjectResponse addMember(Long projectId, Long userId) {
        Project project = findProject(projectId);
        User user = userService.findUser(userId);
        if (project.hasMember(userId)) {
            throw new BadRequestException("User " + userId + " is already a member of project " + projectId);
        }
        project.getMembers().add(user);
        return ProjectResponse.from(project);
    }

    @Transactional
    public ProjectResponse removeMember(Long projectId, Long userId) {
        Project project = findProject(projectId);
        userService.findUser(userId);
        if (!project.hasMember(userId)) {
            throw new BadRequestException("User " + userId + " is not a member of project " + projectId);
        }
        project.removeMember(userId);
        // Someone who left the team cannot keep tasks of this project -> unassign them.
        taskRepository.findAllByProjectIdAndAssigneeId(projectId, userId)
                .forEach(task -> task.setAssignee(null));
        return ProjectResponse.from(project);
    }

    /** Used by other services; throws 404 if the project does not exist. */
    public Project findProject(Long id) {
        return projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project", id));
    }
}
