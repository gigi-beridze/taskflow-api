-- =====================================================================
-- TaskFlow API - MySQL schema (course project 12)
-- Equivalent to what Hibernate generates from the JPA entities
-- (spring.jpa.hibernate.ddl-auto=update). Use this script to create the
-- database by hand, e.g. on the university MySQL server:
--     mysql -h <host> -u <user> -p < db/schema.sql
-- =====================================================================

CREATE DATABASE IF NOT EXISTS task_manager
    CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE task_manager;

-- Users (team members)
CREATE TABLE IF NOT EXISTS users (
    id    BIGINT       NOT NULL AUTO_INCREMENT,
    name  VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email)
) ENGINE = InnoDB;

-- Projects
CREATE TABLE IF NOT EXISTS projects (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    name        VARCHAR(150)  NOT NULL,
    description VARCHAR(1000) NULL,
    PRIMARY KEY (id)
) ENGINE = InnoDB;

-- Team membership: N:M between projects and users
CREATE TABLE IF NOT EXISTS project_members (
    project_id BIGINT NOT NULL,
    user_id    BIGINT NOT NULL,
    PRIMARY KEY (project_id, user_id),
    KEY idx_project_members_user (user_id),
    CONSTRAINT fk_project_members_project FOREIGN KEY (project_id) REFERENCES projects (id),
    CONSTRAINT fk_project_members_user    FOREIGN KEY (user_id)    REFERENCES users (id)
) ENGINE = InnoDB;

-- Tasks: each belongs to one project (required) and may be assigned to one user (optional)
CREATE TABLE IF NOT EXISTS tasks (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    title       VARCHAR(200)  NOT NULL,
    description VARCHAR(2000) NULL,
    priority    ENUM ('HIGH', 'MEDIUM', 'LOW')           NOT NULL,
    status      ENUM ('TODO', 'IN_PROGRESS', 'DONE')     NOT NULL DEFAULT 'TODO',
    project_id  BIGINT        NOT NULL,
    assignee_id BIGINT        NULL,
    created_at  DATETIME(6)   NOT NULL,
    updated_at  DATETIME(6)   NULL,
    PRIMARY KEY (id),
    KEY idx_tasks_project_assignee (project_id, assignee_id),
    KEY idx_tasks_assignee (assignee_id),
    CONSTRAINT fk_tasks_project  FOREIGN KEY (project_id)  REFERENCES projects (id),
    CONSTRAINT fk_tasks_assignee FOREIGN KEY (assignee_id) REFERENCES users (id)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- The "MySQL challenge" query the API runs for
--   GET /api/tasks?projectId=1&assigneeId=2
-- (each condition is disabled when its parameter is NULL)
-- ---------------------------------------------------------------------
-- SELECT t.*, p.name AS project_name, u.name AS assignee_name
-- FROM tasks t
--          JOIN projects p ON p.id = t.project_id
--          LEFT JOIN users u ON u.id = t.assignee_id
-- WHERE (@projectId IS NULL OR t.project_id = @projectId)
--   AND (@assigneeId IS NULL OR t.assignee_id = @assigneeId)
-- ORDER BY t.id;
