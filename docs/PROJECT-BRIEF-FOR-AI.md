# Brief: create the Word project description and the PowerPoint presentation for "TaskFlow API"

You are helping a university student prepare two deliverables for a course project:

1. **Project description**: a Word document (.docx)
2. **Project presentation**: a PowerPoint deck (.pptx)

Everything below is the complete, accurate context of the finished project. Use only these facts and don't invent features, numbers or technologies. **Write both deliverables in Georgian** (keep code, endpoint paths, JSON and technology names in English).

---

## 1. Basic information

| Field | Value |
|---|---|
| Project name | **TaskFlow API** |
| Topic | Course project **topic 12**: "Web-services-based team task management system" (a mini Jira / Trello clone) |
| Author | **Gigi Beridze** (individual project) |
| Year | 2026 |
| Source code | GitHub repository `taskflow-api` |

**Architecture required by the university:**
**Postman (client) → Spring Boot REST web services (Java) → deployed on Tomcat → MySQL database through the JDBC driver**

---

## 2. Goal of the project

Build the backend (REST web services) of a team task management system. Teams create projects, add team members, create tasks with a priority and a status, assign tasks to team members and track progress. All functionality is exposed as REST endpoints and tested with Postman. There is no graphical UI: by the course definition, Postman is the client.

### Functional requirements (all implemented)
1. Create projects and add team members (users) to them.
2. Create tasks with a **priority** (HIGH, MEDIUM, LOW) and a **status** (TODO, IN_PROGRESS, DONE).
3. Assign a task to a specific user. **Rule:** the user must be a member of the task's project.
4. **"MySQL challenge":** filter tasks by `projectId` and `assigneeId`.
5. Change status with a path variable and a query parameter: `PUT /api/tasks/{taskId}/status?value=DONE`.
6. Full CRUD (create, read, update, delete) for users, projects and tasks, tested in Postman.

### Non-functional requirements (all implemented)
- Layered architecture (Controller → Service → Repository) with dependency injection.
- Input validation and one consistent JSON format for every error.
- Correct HTTP methods and status codes (200, 201, 204, 400, 404, 409, 500).
- No passwords in the source code. The database connection is configured through a `.env` file or environment variables, so switching to the university MySQL server needs no code change.
- Deployable as a WAR file to a standalone Tomcat 11 server.

---

## 3. Technologies

| Area | Technology |
|---|---|
| Language | Java 21 (OpenJDK) |
| Framework | Spring Boot 4.2: Spring Web MVC (REST controllers), Spring Data JPA, Bean Validation |
| Persistence / ORM | JPA with Hibernate, on top of the MySQL JDBC driver (`mysql-connector-j`) |
| Application server | Apache Tomcat 11: embedded during development, standalone (WAR deployment) for the final version |
| Database | MySQL: local during development, the university MySQL server for the final version |
| Build tool | Maven (wrapper `./mvnw`), packaging: WAR |
| Testing | Postman collection (53 requests with test scripts); JUnit 5 + MockMvc integration tests (11 tests) on an in-memory H2 database |
| Other | Lombok (generates getters and setters) |
| Tools | IntelliJ IDEA / VS Code, MySQL Workbench, Postman, Git + GitHub |

---

## 4. Architecture (how a request flows)

Layers and responsibilities:

| Layer | Package | Responsibility |
|---|---|---|
| Controller | `controller` | Maps HTTP methods and URLs to Java methods (`@RestController`). Reads path variables (`@PathVariable`), query parameters (`@RequestParam`) and the JSON body (`@RequestBody`). Returns DTOs and status codes. No business logic. |
| DTO | `dto` | Java `record`s describing request and response JSON. Validation rules (`@NotBlank`, `@Email`, `@NotNull`, `@Size`) are checked when `@Valid` is present. |
| Service | `service` | Business rules (e.g. "the assignee must be a project member"). Methods are `@Transactional`. |
| Repository | `repository` | Interfaces extending `JpaRepository`. Spring generates the SQL from method names or from a `@Query`. |
| Entity | `entity` | Classes mapped to database tables (`@Entity`), plus the enums `Priority` and `TaskStatus`. |
| Exception handling | `exception` | `GlobalExceptionHandler` (`@RestControllerAdvice`) converts every exception into one JSON error format. |

**Request example:** `PUT /api/tasks/5/status?value=DONE`
1. Postman sends the HTTP request to Tomcat.
2. Spring routes it to `TaskController.changeStatus`, binding `5` to `taskId` and converting `"DONE"` to the enum `TaskStatus.DONE`.
3. The controller calls `TaskService.changeStatus` (inside a transaction).
4. The service loads the task through `TaskRepository`. If the task doesn't exist, the API returns 404.
5. Hibernate executes `UPDATE tasks SET status='DONE' WHERE id=5` through the JDBC driver.
6. The result is returned as JSON with status 200.

**Dependency injection:** Spring creates each controller, service and repository once (as a singleton bean) and passes them through constructors. For example, `TaskService` receives `TaskRepository`, `ProjectService` and `UserService`.

**WAR deployment:** `ServletInitializer extends SpringBootServletInitializer` is the entry point Tomcat calls. The embedded Tomcat dependency has `provided` scope, so the WAR doesn't bundle a second Tomcat. Spring Boot 4 requires **Tomcat 11** (Jakarta EE 11).

---

## 5. Database design

Four tables:

| Table | Columns | Relationship / JPA mapping |
|---|---|---|
| `users` | id (PK), name (NOT NULL, max 100), email (NOT NULL, UNIQUE, max 150) | |
| `projects` | id (PK), name (NOT NULL, max 150), description (max 1000) | |
| `project_members` | project_id (PK, FK → projects), user_id (PK, FK → users) | **Many-to-many** Project ⇄ User (the team). `@ManyToMany` + `@JoinTable` on `Project.members`. Composite primary key. |
| `tasks` | id (PK), title (NOT NULL, max 200), description (max 2000), priority ENUM(HIGH, MEDIUM, LOW), status ENUM(TODO, IN_PROGRESS, DONE), project_id (FK, NOT NULL), assignee_id (FK, NULL allowed), created_at, updated_at | **Many-to-one** Task → Project (required). **Many-to-one** Task → User as assignee (optional; NULL = unassigned). `@ManyToOne` + `@JoinColumn`. |

Details:
- Enums are stored as text (`EnumType.STRING`, e.g. "HIGH"), so reordering the enum can never corrupt data.
- Index `idx_tasks_project_assignee (project_id, assignee_id)` speeds up the filter query, and index `idx_tasks_assignee` speeds up filtering by assignee.
- Tables are created automatically by Hibernate (`ddl-auto=update`). The same schema is also provided as a SQL script, `db/schema.sql`.
- Demo data script `db/seed.sql`: 8 users, 4 projects (TaskFlow Backend, Mobile App, Company Website, Data Migration), 13 team memberships, 20 tasks with mixed priorities and statuses. It is safe to run more than once.

---

## 6. REST API (22 endpoints)

Base URL: `http://localhost:8080` (embedded Tomcat) or `http://localhost:8080/taskmanager` (standalone Tomcat). Request and response bodies are JSON.

### Users
| Method | URL | Success | Errors |
|---|---|---|---|
| GET | /api/users | 200 | |
| GET | /api/users/{id} | 200 | 404 |
| POST | /api/users | 201 | 400 (validation, duplicate e-mail) |
| PUT | /api/users/{id} | 200 | 400, 404 |
| DELETE | /api/users/{id} | 204 | 404 |

### Projects and team members
| Method | URL | Success | Errors |
|---|---|---|---|
| GET | /api/projects | 200 | |
| GET | /api/projects/{id} | 200 | 404 |
| POST | /api/projects | 201 | 400 |
| PUT | /api/projects/{id} | 200 | 400, 404 |
| DELETE | /api/projects/{id} | 204 | 404 |
| GET | /api/projects/{projectId}/members | 200 | 404 |
| POST | /api/projects/{projectId}/members/{userId} | 200 | 400 (already a member), 404 |
| DELETE | /api/projects/{projectId}/members/{userId} | 200 | 400 (not a member), 404 |

### Tasks
| Method | URL | Success | Errors |
|---|---|---|---|
| POST | /api/projects/{projectId}/tasks | 201 (status starts as TODO) | 400 (validation / assignee not a member), 404 |
| GET | /api/projects/{projectId}/tasks | 200 | 404 |
| GET | /api/tasks?projectId=&assigneeId=&status=&priority= | 200 (all params optional) | 400 (invalid enum) |
| GET | /api/tasks/{id} | 200 | 404 |
| PUT | /api/tasks/{id} | 200 | 400, 404 |
| DELETE | /api/tasks/{id} | 204 | 404 |
| PUT | /api/tasks/{taskId}/assign/{userId} | 200 | 400 (user not a project member), 404 |
| DELETE | /api/tasks/{taskId}/assign | 200 (unassign) | 404 |
| PUT | /api/tasks/{taskId}/status?value=DONE | 200 | 400 (invalid or missing value), 404 |

### Example request and response
```
POST /api/projects/1/tasks
{ "title": "Design database schema", "priority": "HIGH", "assigneeId": 2 }

201 Created
{
  "id": 1, "title": "Design database schema", "description": null,
  "priority": "HIGH", "status": "TODO",
  "projectId": 1, "projectName": "TaskFlow Backend",
  "assignee": { "id": 2, "name": "Ana", "email": "ana@taskflow.ge" },
  "createdAt": "2026-12-13T12:00:00", "updatedAt": "2026-12-13T12:00:00"
}
```

---

## 7. Key implementation details

### 7.1 The "MySQL challenge": filtering
One JPQL query in `TaskRepository.search()` handles every combination of filters (project only, assignee only, both, or none, optionally with status and priority):
```sql
SELECT t FROM Task t
JOIN FETCH t.project p
LEFT JOIN FETCH t.assignee a
WHERE (:projectId  IS NULL OR p.id = :projectId)
  AND (:assigneeId IS NULL OR a.id = :assigneeId)
  AND (:status     IS NULL OR t.status = :status)
  AND (:priority   IS NULL OR t.priority = :priority)
ORDER BY t.id
```
- When a parameter is missing, it is NULL and its condition is switched off.
- `LEFT JOIN` keeps unassigned tasks in the results.
- `JOIN FETCH` loads the project and assignee in the same SELECT, which avoids the "N+1 queries" problem.
- The composite index (project_id, assignee_id) makes the query fast.

### 7.2 Status change with a path variable and a query parameter
In `PUT /api/tasks/{taskId}/status?value=DONE`:
- `{taskId}` is bound with `@PathVariable`.
- `value` is bound with `@RequestParam`, and Spring converts it to the `TaskStatus` enum automatically.
- An invalid value (e.g. `FINISHED`) returns 400 with the list of allowed values.
- A missing value also returns 400.

### 7.3 Business rules
- A task can be assigned **only to a member of its project**. Otherwise the API returns 400, with a hint on how to add the user to the project.
- A user can't be added to the same project twice (400). E-mails are unique, compared case-insensitively (400).
- New tasks always start as TODO.
- Removing a member from a project unassigns their tasks in that project.
- Deleting a user removes them from all teams and unassigns their tasks.
- Deleting a project deletes its tasks.

### 7.4 Validation and error handling
Request bodies are Java records with validation annotations, checked by `@Valid`. Every error uses the same JSON format:
```json
{
  "timestamp": "2026-12-13T12:00:00",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/projects/1/tasks",
  "fieldErrors": { "title": "title is required" }
}
```
| Exception | Status | When |
|---|---|---|
| ResourceNotFoundException | 404 | An id that does not exist |
| BadRequestException | 400 | A business rule is broken |
| MethodArgumentNotValidException | 400 | `@Valid` failed |
| MethodArgumentTypeMismatchException | 400 | Invalid path/query value (e.g. `?value=FINISHED`) |
| HttpMessageNotReadableException | 400 | Malformed JSON or an unknown enum in the body |
| DataIntegrityViolationException | 409 | A database constraint is violated |
| Any other exception | 500 | Unexpected error (logged; details hidden from the client) |

### 7.5 Configuration
- Settings are read from a `.env` file in the project root (git-ignored). `.env.example` is the committed template.
- Variables: `SERVER_PORT` (default 8080), `DB_URL` (default local MySQL `task_manager`), `DB_USERNAME` (default root), `DB_PASSWORD`, `JPA_DDL_AUTO` (default update), `JPA_SHOW_SQL` (default true).
- Real environment variables override `.env`.
- Switching to the university MySQL server means changing only `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`. No code changes.

---

## 8. Testing

### Postman
- Collection `TaskFlow-API.postman_collection.json` with **53 requests** in 6 folders: Users, Projects, Project members, Tasks, Filtering (MySQL challenge), Cleanup.
- Uses the variable `{{baseUrl}}`. IDs returned by POST requests are saved into collection variables.
- Every request has a test script (Tests tab) that checks the status code, key response fields and, for error cases, the error format.
- Covers both happy paths and error cases: duplicate e-mail, validation errors, not found, duplicate member, assigning an outsider (400), invalid status value, missing status value, invalid priority.
- The collection creates its own data and deletes it at the end, so it can be re-run any time.
- **Result: 53/53 passed, on embedded Tomcat and on the WAR deployed to standalone Tomcat 11.**
- Two environments: "TaskFlow - local" (`http://localhost:8080`) and "TaskFlow - Tomcat (WAR)" (`http://localhost:8080/taskmanager`).

### Automated tests
- 11 tests: 10 JUnit 5 + MockMvc integration tests, plus 1 test that checks the application starts.
- They run against an in-memory H2 database, so they never touch real data.
- They cover CRUD, validation, duplicates, the membership rule, status changes, filtering and cascading deletes.
- They run with `./mvnw test` and automatically on every `./mvnw package`. **All pass.**

---

## 9. Deployment and running

Run locally:
```
brew services start mysql
cp .env.example .env        (set DB_PASSWORD)
./mvnw spring-boot:run      → http://localhost:8080/api/users
```
Deploy to standalone Tomcat 11:
```
./mvnw clean package                         → target/taskmanager.war (tests run first)
cp target/taskmanager.war <tomcat>/webapps/
DB_PASSWORD=... <tomcat>/bin/catalina.sh run → http://localhost:8080/taskmanager/api/users
```

---

## 10. Development process (for the "how we did it" part)

The project was built in steps, each committed separately to Git and pushed to GitHub:
1. Environment setup: Java 21, Spring Boot project generation (WAR packaging), local MySQL, connection configuration.
2. User CRUD.
3. Consistent error handling (custom exceptions + global handler), DTOs and validation.
4. Projects and team members (many-to-many relationship).
5. Tasks: enums, assignment with the membership rule, status change, the filter query.
6. Automated integration tests.
7. Postman collection with tests and environments.
8. SQL schema and demo data scripts, plus database indexes.
9. WAR build and deployment to standalone Tomcat 11.
10. Documentation: README, diagrams, this description and the presentation.
11. Configuration through a `.env` file with default values.

### Author
This is an individual project. Gigi Beridze did all of it: design, implementation, testing, deployment and documentation.

### Possible future extensions
Authentication (Spring Security + JWT), pagination of task lists, comments and due dates on tasks, a web front-end (React / Next.js) using the same API.

---

## 11. Images available (attach if your tool supports uploads)
- `docs/diagrams/architecture.png`: architecture diagram (Postman → Controllers → Services → Repositories → MySQL inside Spring Boot on Tomcat 11, with GlobalExceptionHandler)
- `docs/diagrams/er-diagram.png`: ER diagram of the 4 tables and their relationships

If the images can't be attached, recreate the diagrams from the descriptions in sections 4 and 5.

---

# TASK A: Word document (project description)

Create a professional, well-formatted Word document (A4, about 10–14 pages) with this structure:

1. **Title page:** project name, subtitle "Web-services-based team task management system (mini Jira / Trello)", "Course project, Topic 12", author (Gigi Beridze), year 2026.
2. **Table of contents.**
3. **Introduction and goal:** problem statement, goal, functional and non-functional requirements.
4. **Technologies:** table with a short justification for each choice.
5. **System architecture:** architecture diagram, layer table, request flow example, dependency injection explanation.
6. **Database design:** ER diagram, table descriptions, relationships and their JPA mappings, indexes, enum storage.
7. **REST API:** endpoint tables (users, projects/members, tasks) with status codes, plus the request/response example.
8. **Implementation details:** the filter query (MySQL challenge) with explanation, status change via query parameter, business rules, validation and error handling (with the error table and JSON example).
9. **Testing:** Postman (structure, variables, test scripts, results 53/53) and automated tests (11 tests). Include a clearly marked placeholder: "[Insert Postman screenshots: Runner summary, filter request, status change, error example]".
10. **Deployment and configuration:** running locally, `.env` configuration, WAR on Tomcat 11, switching to the university MySQL.
11. **Development process.**
12. **Conclusion and future extensions.**

Style: formal academic tone, consistent headings, tables with header shading, code in a monospace font, figure captions ("Figure 1 - System architecture"), page numbers in the footer.

# TASK B: PowerPoint presentation

Create a 10–12 slide presentation (16:9) for a 10–15 minute talk. Use a clean, modern design with few words per slide and visuals on every slide. Add **speaker notes** to every slide that explain what to say.

Suggested slides:
1. **Title:** TaskFlow API, subtitle, "Postman → Spring Boot REST → Tomcat 11 → MySQL (JDBC)", topic 12, author Gigi Beridze, 2026.
2. **Problem and goal:** why teams need task management; what we built.
3. **Requirements:** the 6 functional requirements as icon cards.
4. **Technologies:** tech stack logos/chips (Java 21, Spring Boot 4.2, Spring Data JPA, Hibernate, MySQL + JDBC, Tomcat 11, Maven, Postman).
5. **Architecture:** diagram plus a one-line description per layer.
6. **Database model:** ER diagram plus the 3 relationships (N:M team, N:1 task→project, 0..1 task→assignee).
7. **REST API:** the most important endpoints, color-coded by HTTP method.
8. **MySQL challenge:** the filter query with 3 callouts (NULL switches a condition off, LEFT JOIN keeps unassigned tasks, composite index).
9. **Business rules and error handling:** rules list plus an example error JSON.
10. **Testing:** big numbers: 53/53 Postman requests passed, 11 automated tests, 2 servers verified.
11. **Deployment:** 4 steps (build WAR → deploy to Tomcat 11 → configure .env / environment variables → run), plus the university DB switch.
12. **Conclusion:** summary checklist, future extensions, "Thank you / Questions?".

