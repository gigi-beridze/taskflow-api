package com.taskmanager.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "projects")
@Getter @Setter
@NoArgsConstructor
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 1000)
    private String description;

    /**
     * Team members: many projects <-> many users (N:M).
     * JPA creates the join table:
     *   project_members(project_id FK -> projects.id, user_id FK -> users.id), PK(project_id, user_id)
     * Laravel analogy: belongsToMany(User::class, 'project_members').
     * EAGER = members are loaded together with the project.
     */
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
            name = "project_members",
            joinColumns = @JoinColumn(name = "project_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id")
    )
    private Set<User> members = new HashSet<>();

    public Project(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public boolean hasMember(Long userId) {
        return members.stream().anyMatch(u -> u.getId().equals(userId));
    }

    public void removeMember(Long userId) {
        members.removeIf(u -> u.getId().equals(userId));
    }
}
