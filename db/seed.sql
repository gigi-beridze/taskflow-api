-- Sample data for demos / screenshots. Run after schema.sql:
--     mysql -u root -p task_manager < db/seed.sql
USE task_manager;

INSERT INTO users (name, email) VALUES
    ('Gigi Beridze',   'gigi@taskflow.ge'),
    ('Ana Kapanadze',  'ana@taskflow.ge'),
    ('Luka Gelashvili','luka@taskflow.ge'),
    ('Nino Lomidze',   'nino@taskflow.ge');

INSERT INTO projects (name, description) VALUES
    ('TaskFlow Backend', 'Spring Boot REST API for the course project'),
    ('Mobile App',       'Client application for TaskFlow');

-- Team membership (project_members)
INSERT INTO project_members (project_id, user_id)
SELECT p.id, u.id FROM projects p JOIN users u
WHERE (p.name = 'TaskFlow Backend' AND u.email IN ('gigi@taskflow.ge', 'ana@taskflow.ge', 'luka@taskflow.ge'))
   OR (p.name = 'Mobile App'       AND u.email IN ('gigi@taskflow.ge', 'nino@taskflow.ge'));

INSERT INTO tasks (title, description, priority, status, project_id, assignee_id, created_at, updated_at)
SELECT x.title, x.description, x.priority, x.status, p.id, u.id, NOW(6), NOW(6)
FROM (
    SELECT 'Design database schema' AS title, 'ER diagram + tables' AS description, 'HIGH' AS priority, 'DONE' AS status, 'TaskFlow Backend' AS project, 'gigi@taskflow.ge' AS email
    UNION ALL SELECT 'Implement task filtering', 'projectId + assigneeId', 'HIGH', 'IN_PROGRESS', 'TaskFlow Backend', 'gigi@taskflow.ge'
    UNION ALL SELECT 'Global exception handler', NULL, 'MEDIUM', 'DONE', 'TaskFlow Backend', 'ana@taskflow.ge'
    UNION ALL SELECT 'Postman collection', 'Happy paths + errors', 'MEDIUM', 'TODO', 'TaskFlow Backend', 'luka@taskflow.ge'
    UNION ALL SELECT 'Deploy WAR to Tomcat', NULL, 'LOW', 'TODO', 'TaskFlow Backend', NULL
    UNION ALL SELECT 'Login screen', NULL, 'HIGH', 'TODO', 'Mobile App', 'nino@taskflow.ge'
    UNION ALL SELECT 'Task board UI', NULL, 'MEDIUM', 'TODO', 'Mobile App', 'gigi@taskflow.ge'
) x
JOIN projects p ON p.name = x.project
LEFT JOIN users u ON u.email = x.email;
