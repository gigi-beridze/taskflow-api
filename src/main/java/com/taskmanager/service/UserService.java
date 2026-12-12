package com.taskmanager.service;

import com.taskmanager.dto.UserRequest;
import com.taskmanager.dto.UserResponse;
import com.taskmanager.entity.User;
import com.taskmanager.exception.BadRequestException;
import com.taskmanager.exception.ResourceNotFoundException;
import com.taskmanager.repository.ProjectRepository;
import com.taskmanager.repository.TaskRepository;
import com.taskmanager.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;

    // Constructor injection: Spring creates the repositories and passes them in
    // (like Laravel's service container resolving constructor type-hints).
    public UserService(UserRepository userRepository, ProjectRepository projectRepository,
                       TaskRepository taskRepository) {
        this.userRepository = userRepository;
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
    }

    public List<UserResponse> getAll() {
        return userRepository.findAll().stream().map(UserResponse::from).toList();
    }

    public UserResponse getById(Long id) {
        return UserResponse.from(findUser(id));
    }

    @Transactional
    public UserResponse create(UserRequest request) {
        String email = normalize(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new BadRequestException("Email '" + email + "' is already in use");
        }
        User saved = userRepository.save(new User(request.name().trim(), email));
        return UserResponse.from(saved);
    }

    @Transactional
    public UserResponse update(Long id, UserRequest request) {
        User user = findUser(id);
        String email = normalize(request.email());
        if (userRepository.existsByEmailAndIdNot(email, id)) {
            throw new BadRequestException("Email '" + email + "' is already in use");
        }
        user.setName(request.name().trim());
        user.setEmail(email);
        // No save() needed: inside a transaction, changes to a managed entity are
        // flushed automatically on commit ("dirty checking").
        return UserResponse.from(user);
    }

    @Transactional
    public void delete(Long id) {
        User user = findUser(id);
        // Remove the user from every project team first, otherwise the
        // project_members foreign key would block the DELETE.
        projectRepository.findAllByMembersId(id).forEach(p -> p.removeMember(id));
        // Their tasks stay in the project but become unassigned (tasks.assignee_id = NULL).
        taskRepository.findAllByAssigneeId(id).forEach(t -> t.setAssignee(null));
        userRepository.delete(user);
    }

    /** Used by other services; throws 404 if the user does not exist. */
    public User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", id));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase();
    }
}
