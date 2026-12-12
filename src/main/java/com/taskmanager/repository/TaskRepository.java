package com.taskmanager.repository;

import com.taskmanager.entity.Priority;
import com.taskmanager.entity.Task;
import com.taskmanager.entity.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TaskRepository extends JpaRepository<Task, Long> {

    /**
     * The "MySQL challenge": filter tasks by project and/or assignee (and optionally status/priority).
     * Every parameter is optional - when a parameter is NULL its condition is switched off by
     * "(:param IS NULL OR ...)", so ONE query covers all combinations.
     *
     * JOIN FETCH loads project + assignee in the same SELECT (avoids the N+1 query problem).
     * LEFT JOIN for assignee, because unassigned tasks (assignee_id IS NULL) must still be returned.
     *
     * Roughly the SQL Hibernate sends to MySQL:
     *   SELECT t.*, p.*, u.* FROM tasks t
     *   JOIN projects p ON p.id = t.project_id
     *   LEFT JOIN users u ON u.id = t.assignee_id
     *   WHERE (? IS NULL OR p.id = ?) AND (? IS NULL OR u.id = ?) ...
     *   ORDER BY t.id
     */
    @Query("""
            SELECT t FROM Task t
            JOIN FETCH t.project p
            LEFT JOIN FETCH t.assignee a
            WHERE (:projectId IS NULL OR p.id = :projectId)
              AND (:assigneeId IS NULL OR a.id = :assigneeId)
              AND (:status IS NULL OR t.status = :status)
              AND (:priority IS NULL OR t.priority = :priority)
            ORDER BY t.id
            """)
    List<Task> search(@Param("projectId") Long projectId,
                      @Param("assigneeId") Long assigneeId,
                      @Param("status") TaskStatus status,
                      @Param("priority") Priority priority);

    // Derived queries (SQL generated from the method name):
    List<Task> findAllByProjectId(Long projectId);                              // WHERE project_id = ?
    List<Task> findAllByAssigneeId(Long assigneeId);                            // WHERE assignee_id = ?
    List<Task> findAllByProjectIdAndAssigneeId(Long projectId, Long assigneeId); // WHERE project_id = ? AND assignee_id = ?
}
