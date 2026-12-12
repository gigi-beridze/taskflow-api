package com.taskmanager.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
// Composite index speeds up the filter "WHERE project_id = ? AND assignee_id = ?"
@Table(name = "tasks", indexes = {
        @Index(name = "idx_tasks_project_assignee", columnList = "project_id, assignee_id"),
        @Index(name = "idx_tasks_assignee", columnList = "assignee_id")
})
@Getter @Setter
@NoArgsConstructor
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 2000)
    private String description;

    // EnumType.STRING stores "HIGH" in the column instead of the ordinal 0/1/2,
    // so reordering the enum can never corrupt existing rows.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Priority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TaskStatus status = TaskStatus.TODO;

    /**
     * Many tasks belong to one project (N:1). Column tasks.project_id -> projects.id, required.
     * Laravel analogy: belongsTo(Project::class).
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    /** Many tasks can be assigned to one user (N:1). Nullable = task can be unassigned. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignee_id")
    private User assignee;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
