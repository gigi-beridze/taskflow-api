-- =====================================================================
-- TaskFlow API - demo data
-- Safe to run more than once: rows that already exist are skipped.
-- Run after the tables exist (start the app once, or run schema.sql):
--     mysql -u root -p task_manager < db/seed.sql
-- =====================================================================
USE task_manager;

-- ---------------------------------------------------------------------
-- Users (email is UNIQUE -> INSERT IGNORE skips existing ones)
-- ---------------------------------------------------------------------
INSERT IGNORE INTO users (name, email) VALUES
    ('Gigi Beridze',      'gigi@taskflow.ge'),
    ('Ana Kapanadze',     'ana@taskflow.ge'),
    ('Luka Gelashvili',   'luka@taskflow.ge'),
    ('Nino Lomidze',      'nino@taskflow.ge'),
    ('Giorgi Tsiklauri',  'giorgi@taskflow.ge'),
    ('Mariam Abashidze',  'mariam@taskflow.ge'),
    ('Davit Chkheidze',   'davit@taskflow.ge'),
    ('Salome Javakhishvili', 'salome@taskflow.ge');

-- ---------------------------------------------------------------------
-- Projects (skipped if a project with the same name exists)
-- ---------------------------------------------------------------------
INSERT INTO projects (name, description)
SELECT x.name, x.description
FROM (
    SELECT 'TaskFlow Backend' AS name, 'Spring Boot REST API for the course project' AS description
    UNION ALL SELECT 'Mobile App', 'iOS / Android client for TaskFlow'
    UNION ALL SELECT 'Company Website', 'Marketing site and landing pages (Next.js)'
    UNION ALL SELECT 'Data Migration', 'Move legacy data from the old system to MySQL'
) x
WHERE NOT EXISTS (SELECT 1 FROM projects p WHERE p.name = x.name);

-- ---------------------------------------------------------------------
-- Team membership (composite PK -> INSERT IGNORE skips duplicates)
-- ---------------------------------------------------------------------
INSERT IGNORE INTO project_members (project_id, user_id)
SELECT p.id, u.id
FROM (
    SELECT 'TaskFlow Backend' AS project, 'gigi@taskflow.ge' AS email
    UNION ALL SELECT 'TaskFlow Backend', 'ana@taskflow.ge'
    UNION ALL SELECT 'TaskFlow Backend', 'luka@taskflow.ge'
    UNION ALL SELECT 'TaskFlow Backend', 'giorgi@taskflow.ge'
    UNION ALL SELECT 'Mobile App',       'gigi@taskflow.ge'
    UNION ALL SELECT 'Mobile App',       'nino@taskflow.ge'
    UNION ALL SELECT 'Mobile App',       'mariam@taskflow.ge'
    UNION ALL SELECT 'Company Website',  'ana@taskflow.ge'
    UNION ALL SELECT 'Company Website',  'davit@taskflow.ge'
    UNION ALL SELECT 'Company Website',  'salome@taskflow.ge'
    UNION ALL SELECT 'Data Migration',   'luka@taskflow.ge'
    UNION ALL SELECT 'Data Migration',   'giorgi@taskflow.ge'
    UNION ALL SELECT 'Data Migration',   'mariam@taskflow.ge'
) m
JOIN projects p ON p.name = m.project
JOIN users u    ON u.email = m.email;

-- ---------------------------------------------------------------------
-- Tasks (skipped if the same title already exists in that project).
-- Every assignee is a member of the task's project (the API's rule);
-- NULL email = unassigned task.
-- ---------------------------------------------------------------------
INSERT INTO tasks (title, description, priority, status, project_id, assignee_id, created_at, updated_at)
SELECT x.title, x.description, x.priority, x.status, p.id, u.id, NOW(6), NOW(6)
FROM (
    -- TaskFlow Backend
    SELECT 'Design database schema' AS title, 'ER diagram + users/projects/tasks tables' AS description, 'HIGH' AS priority, 'DONE' AS status, 'TaskFlow Backend' AS project, 'gigi@taskflow.ge' AS email
    UNION ALL SELECT 'Implement task filtering', 'GET /api/tasks?projectId=&assigneeId=', 'HIGH', 'DONE', 'TaskFlow Backend', 'gigi@taskflow.ge'
    UNION ALL SELECT 'Global exception handler', 'Consistent JSON error format', 'MEDIUM', 'DONE', 'TaskFlow Backend', 'ana@taskflow.ge'
    UNION ALL SELECT 'Request validation with DTOs', '@Valid + Bean Validation on records', 'MEDIUM', 'IN_PROGRESS', 'TaskFlow Backend', 'ana@taskflow.ge'
    UNION ALL SELECT 'Postman collection', 'Happy paths + error cases with tests', 'MEDIUM', 'IN_PROGRESS', 'TaskFlow Backend', 'luka@taskflow.ge'
    UNION ALL SELECT 'Deploy WAR to Tomcat 11', NULL, 'HIGH', 'TODO', 'TaskFlow Backend', 'giorgi@taskflow.ge'
    UNION ALL SELECT 'Switch to university MySQL', 'Update DB_URL / DB_USERNAME / DB_PASSWORD', 'LOW', 'TODO', 'TaskFlow Backend', NULL
    -- Mobile App
    UNION ALL SELECT 'Login screen', 'Email + password form', 'HIGH', 'IN_PROGRESS', 'Mobile App', 'nino@taskflow.ge'
    UNION ALL SELECT 'Task board UI', 'Columns TODO / IN_PROGRESS / DONE', 'HIGH', 'TODO', 'Mobile App', 'gigi@taskflow.ge'
    UNION ALL SELECT 'Push notifications', 'Notify assignee on new task', 'MEDIUM', 'TODO', 'Mobile App', 'mariam@taskflow.ge'
    UNION ALL SELECT 'Dark mode', NULL, 'LOW', 'TODO', 'Mobile App', NULL
    UNION ALL SELECT 'App icon and splash screen', NULL, 'LOW', 'DONE', 'Mobile App', 'mariam@taskflow.ge'
    -- Company Website
    UNION ALL SELECT 'Landing page design', 'Hero, features, pricing sections', 'HIGH', 'DONE', 'Company Website', 'salome@taskflow.ge'
    UNION ALL SELECT 'Contact form', 'Send messages to support email', 'MEDIUM', 'IN_PROGRESS', 'Company Website', 'davit@taskflow.ge'
    UNION ALL SELECT 'SEO meta tags', NULL, 'LOW', 'TODO', 'Company Website', 'ana@taskflow.ge'
    UNION ALL SELECT 'Blog section', 'Markdown-based posts', 'LOW', 'TODO', 'Company Website', NULL
    -- Data Migration
    UNION ALL SELECT 'Export legacy data to CSV', NULL, 'HIGH', 'DONE', 'Data Migration', 'luka@taskflow.ge'
    UNION ALL SELECT 'Write import scripts', 'CSV -> MySQL with validation', 'HIGH', 'IN_PROGRESS', 'Data Migration', 'giorgi@taskflow.ge'
    UNION ALL SELECT 'Verify migrated records', 'Compare row counts and checksums', 'MEDIUM', 'TODO', 'Data Migration', 'mariam@taskflow.ge'
    UNION ALL SELECT 'Decommission old server', NULL, 'LOW', 'TODO', 'Data Migration', NULL
) x
JOIN projects p ON p.name = x.project
LEFT JOIN users u ON u.email = x.email
WHERE NOT EXISTS (SELECT 1 FROM tasks t WHERE t.title = x.title AND t.project_id = p.id);
