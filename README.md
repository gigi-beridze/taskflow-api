# TaskFlow API

Team task management system built on web services, a mini Jira/Trello (course project, topic 12).

**Postman (client) → Spring Boot REST web services (Java 21) → Tomcat 11 → MySQL (JDBC driver)**

You can create projects, add team members, and create tasks with a priority (`HIGH`/`MEDIUM`/`LOW`) and a status (`TODO`/`IN_PROGRESS`/`DONE`). Tasks can be assigned to project members and filtered by project and assignee.

---

## Quick start

**Requirements:** JDK 21, MySQL, Postman. Tomcat 11 is needed only for the WAR deployment.

**First time only:**
```bash
git clone git@github.com:gigi-beridze/taskflow-api.git
cd taskflow-api
cp .env.example .env          # then open .env and set DB_PASSWORD=<your MySQL password>
```

**Every time:**
```bash
brew services start mysql     # 1. start MySQL
./mvnw spring-boot:run        # 2. start the API (reads .env automatically)
```
Wait for `Started TaskmanagerApplication`. The API is at **http://localhost:8080/api/users**. Stop it with `Ctrl + C`.

**Test in Postman:**
1. **Import** the 3 files in [`postman/`](postman) (only needed once).
2. Select the environment **"TaskFlow - local"** (top right).
3. Right-click the **TaskFlow API** collection → **Run collection** → **Run**. You should see **53/53 passed**.

**Useful commands:**

| What | Command |
|---|---|
| Load demo data (8 users, 4 projects, 20 tasks) | `mysql -u root -p task_manager < db/seed.sql` |
| Run the automated tests (no MySQL needed) | `./mvnw test` |
| Build the WAR | `./mvnw clean package` → `target/taskmanager.war` |
| Run the WAR on standalone Tomcat | see [section 5](#5-deploying-the-war-to-standalone-tomcat-11) |
| Use the university database | change the `DB_` lines in `.env`, see [section 6](#6-switching-to-the-university-mysql-server) |

**Troubleshooting:**

| Error | Fix |
|---|---|
| `Communications link failure` | MySQL isn't running: `brew services start mysql` |
| `Access denied for user 'root'` | Wrong `DB_PASSWORD` in `.env` |
| `Port 8080 already in use` | Find what's using it with `lsof -i :8080` and stop it, or set `SERVER_PORT=8081` in `.env` |
| `./mvnw: Permission denied` | `chmod +x mvnw` |
| IntelliJ Maven sync fails | Run from the terminal with `./mvnw spring-boot:run`, or add the `.env` values as environment variables in the IntelliJ run configuration |

---

## 1. Tech stack

| Layer | Technology |
|---|---|
| Language | Java 21 (OpenJDK) |
| Framework | Spring Boot 4.2 (Spring Web MVC, Spring Data JPA, Bean Validation) |
| ORM | Hibernate (JPA), which uses the MySQL JDBC driver `mysql-connector-j` |
| Server | Apache Tomcat 11: embedded during development, standalone for the WAR deployment |
| Database | MySQL (local during development, university server for submission) |
| Build | Maven wrapper (`./mvnw`), packaging `war` |
| Testing | JUnit 5 + MockMvc (H2 in-memory DB), Postman collection |
| Other | Lombok (getters/setters) |

## 2. Architecture

```mermaid
flowchart LR
    PM[Postman client] -- HTTP/JSON --> C
    subgraph Tomcat 11
      subgraph Spring Boot app
        C[Controllers<br/>@RestController] --> S[Services<br/>@Service, business rules, @Transactional]
        S --> R[Repositories<br/>Spring Data JPA]
        GEH[GlobalExceptionHandler<br/>@RestControllerAdvice] -.-> C
      end
    end
    R -- JDBC / SQL --> DB[(MySQL<br/>task_manager)]
```

| Layer | Package | Responsibility | Laravel / Node analogy |
|---|---|---|---|
| Controller | `controller` | Map URLs and HTTP methods to Java methods. Read path/query/body. Return DTOs and status codes. | Controllers / Express routes |
| DTO | `dto` | Request and response JSON shapes (Java `record`s) plus validation rules | FormRequest / API Resource |
| Service | `service` | Business rules, e.g. "assignee must be a project member". Transactions. | Service classes |
| Repository | `repository` | Database access. SQL is generated from method names or `@Query` | Eloquent model queries / Prisma client |
| Entity | `entity` | Java classes mapped to tables (`@Entity`) | Eloquent models |
| Exception | `exception` | Turns exceptions into one JSON error format | `app/Exceptions/Handler.php` / error middleware |

Dependencies are wired with **constructor injection**: Spring creates each `@Service`/`@Repository` once (a singleton bean) and passes it into the constructors that need it.

## 3. Database model (ER diagram)

```mermaid
erDiagram
    USERS {
        BIGINT id PK
        VARCHAR name "NOT NULL"
        VARCHAR email "NOT NULL, UNIQUE"
    }
    PROJECTS {
        BIGINT id PK
        VARCHAR name "NOT NULL"
        VARCHAR description
    }
    PROJECT_MEMBERS {
        BIGINT project_id PK, FK
        BIGINT user_id PK, FK
    }
    TASKS {
        BIGINT id PK
        VARCHAR title "NOT NULL"
        VARCHAR description
        ENUM priority "HIGH | MEDIUM | LOW"
        ENUM status "TODO | IN_PROGRESS | DONE"
        BIGINT project_id FK "NOT NULL"
        BIGINT assignee_id FK "NULL"
        DATETIME created_at
        DATETIME updated_at
    }
    PROJECTS ||--o{ PROJECT_MEMBERS : "has members"
    USERS ||--o{ PROJECT_MEMBERS : "is member of"
    PROJECTS ||--o{ TASKS : contains
    USERS |o--o{ TASKS : "assigned to"
```

| Relationship | Type | JPA mapping |
|---|---|---|
| Project ↔ User (team) | N:M | `@ManyToMany` + `@JoinTable(name = "project_members")` on `Project.members` |
| Task → Project | N:1, required | `@ManyToOne(optional = false)` + `@JoinColumn(name = "project_id")` |
| Task → User (assignee) | N:1, optional | `@ManyToOne` + `@JoinColumn(name = "assignee_id")` (nullable) |

The full DDL is in [`db/schema.sql`](db/schema.sql) and the demo data in [`db/seed.sql`](db/seed.sql).

## 4. Running locally

Prerequisites: JDK 21, MySQL running (`brew services start mysql`).

```bash
# 1. Create your local config from the template and set your MySQL password in it
cp .env.example .env
#    then edit .env -> DB_PASSWORD=your-mysql-root-password

# 2. Run with embedded Tomcat (Hibernate creates or updates the tables automatically)
./mvnw spring-boot:run
# -> http://localhost:8080/api/users

# 3. (optional) load demo data
mysql -u root -p task_manager < db/seed.sql
```

### Configuration (`.env`)

`application.properties` imports `.env` from the project root (`spring.config.import=optional:file:.env[.properties]`). `.env` is git-ignored. `.env.example` is the committed template.

| Variable | Default (if not set anywhere) | Purpose |
|---|---|---|
| `SERVER_PORT` | `8080` | HTTP port |
| `DB_URL` | `jdbc:mysql://localhost:3306/task_manager?createDatabaseIfNotExist=true` | JDBC URL |
| `DB_USERNAME` | `root` | MySQL user |
| `DB_PASSWORD` | *(empty)* | MySQL password |
| `JPA_DDL_AUTO` | `update` | `update` / `validate` / `none` |
| `JPA_SHOW_SQL` | `true` | print SQL in the console |

Priority: **real environment variables > `.env` > defaults**. For example, `DB_PASSWORD=x ./mvnw spring-boot:run` overrides `.env` for one run.

Run the automated tests. They use an in-memory H2 database, so MySQL isn't needed:

```bash
./mvnw test
```

## 5. Deploying the WAR to standalone Tomcat 11

Spring Boot 4 targets Jakarta EE 11, so it needs **Tomcat 11**. Tomcat 10 won't work.

```bash
brew install tomcat                       # installs Tomcat 11
./mvnw clean package                      # runs the tests and builds target/taskmanager.war

TOMCAT=$(brew --prefix tomcat)/libexec
cp target/taskmanager.war $TOMCAT/webapps/

# Tomcat starts from its own folder and does NOT read the project's .env,
# so pass the password as an environment variable:
DB_PASSWORD='...' $TOMCAT/bin/catalina.sh run     # or: catalina.sh start / stop
# -> http://localhost:8080/taskmanager/api/users
```

Stop the `./mvnw spring-boot:run` app first, because both use port 8080. In Postman, select the environment **"TaskFlow - Tomcat (WAR)"** (`baseUrl = http://localhost:8080/taskmanager`).

The WAR works because `ServletInitializer extends SpringBootServletInitializer`. Tomcat calls it instead of `main()`. In `pom.xml`, `spring-boot-starter-tomcat` has `provided` scope, so the WAR doesn't bundle a second Tomcat.

To keep the password set permanently, create `$TOMCAT/bin/setenv.sh` (this file is outside git):

```bash
export DB_URL='jdbc:mysql://localhost:3306/task_manager'
export DB_USERNAME='root'
export DB_PASSWORD='...'
```

## 6. Switching to the university MySQL server

No code changes are needed. In `.env`, use the "university server" lines from `.env.example`:

```properties
DB_URL=jdbc:mysql://<university-host>:3306/<db-name>
DB_USERNAME=<student-user>
DB_PASSWORD=<password>
```

Then run `./mvnw spring-boot:run` again. For standalone Tomcat, put the same values in `setenv.sh` (see section 5). Tomcat starts from its own folder, so it won't find the project's `.env`.

If the student account can't create tables, run `db/schema.sql` on that server first (change `task_manager` to the database name you were given).

## 7. REST API

Base URL: `http://localhost:8080` (embedded) or `http://localhost:8080/taskmanager` (standalone Tomcat).

### Users
| Method | URL | Body | Success | Errors |
|---|---|---|---|---|
| GET | `/api/users` | | 200 list | |
| GET | `/api/users/{id}` | | 200 | 404 |
| POST | `/api/users` | `{"name","email"}` | 201 | 400 validation / duplicate email |
| PUT | `/api/users/{id}` | `{"name","email"}` | 200 | 400, 404 |
| DELETE | `/api/users/{id}` | | 204 | 404 |

### Projects and members
| Method | URL | Body | Success | Errors |
|---|---|---|---|---|
| GET | `/api/projects` | | 200 list (with members) | |
| GET | `/api/projects/{id}` | | 200 | 404 |
| POST | `/api/projects` | `{"name","description"}` | 201 | 400 |
| PUT | `/api/projects/{id}` | `{"name","description"}` | 200 | 400, 404 |
| DELETE | `/api/projects/{id}` | | 204 (its tasks are deleted too) | 404 |
| GET | `/api/projects/{projectId}/members` | | 200 list of users | 404 |
| POST | `/api/projects/{projectId}/members/{userId}` | | 200 project | 400 already a member, 404 |
| DELETE | `/api/projects/{projectId}/members/{userId}` | | 200 project (their tasks there become unassigned) | 400 not a member, 404 |

### Tasks
| Method | URL | Body | Success | Errors |
|---|---|---|---|---|
| POST | `/api/projects/{projectId}/tasks` | `{"title","description","priority","assigneeId"?}` | 201 (status = `TODO`) | 400 validation / assignee not a member, 404 |
| GET | `/api/projects/{projectId}/tasks` | | 200 list | 404 |
| GET | `/api/tasks?projectId=&assigneeId=&status=&priority=` | | 200 list (all params optional) | 400 bad enum |
| GET | `/api/tasks/{id}` | | 200 | 404 |
| PUT | `/api/tasks/{id}` | `{"title","description","priority","status"?}` | 200 | 400, 404 |
| DELETE | `/api/tasks/{id}` | | 204 | 404 |
| PUT | `/api/tasks/{taskId}/assign/{userId}` | | 200 | **400 if the user isn't a member of the task's project**, 404 |
| DELETE | `/api/tasks/{taskId}/assign` | | 200 (unassigned) | 404 |
| PUT | `/api/tasks/{taskId}/status?value=DONE` | | 200 | 400 invalid/missing value, 404 |

### Example

```http
POST /api/projects/1/tasks
Content-Type: application/json

{ "title": "Design database schema", "priority": "HIGH", "assigneeId": 2 }
```
```json
{
  "id": 1, "title": "Design database schema", "description": null,
  "priority": "HIGH", "status": "TODO",
  "projectId": 1, "projectName": "TaskFlow Backend",
  "assignee": { "id": 2, "name": "Ana", "email": "ana@taskflow.ge" },
  "createdAt": "2026-12-13T12:00:00", "updatedAt": "2026-12-13T12:00:00"
}
```

### Error format (every error)

```json
{
  "timestamp": "2026-12-13T12:00:00",
  "status": 400,
  "error": "Bad Request",
  "message": "Invalid value 'FINISHED' for parameter 'value'. Allowed values: [TODO, IN_PROGRESS, DONE]",
  "path": "/api/tasks/1/status"
}
```
Validation errors also include `"fieldErrors": { "title": "title is required" }`.

## 8. The "MySQL challenge": filtering

`GET /api/tasks?projectId=1&assigneeId=2` is answered by **one** JPQL query in `TaskRepository.search(...)`. Each condition switches itself off when its parameter is `NULL`:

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

* `LEFT JOIN` on the assignee keeps unassigned tasks in the results.
* `JOIN FETCH` loads the project and assignee in the same SELECT, which avoids the N+1 query problem.
* The composite index `idx_tasks_project_assignee (project_id, assignee_id)` makes the combined filter fast.

## 9. Business rules

* User emails are unique, compared case-insensitively. A duplicate returns 400.
* A user can be added to a project only once. A second add returns 400.
* A task can be assigned only to a **member of the task's project**. Anyone else returns 400.
* New tasks start as `TODO`. Enums are stored as text (`EnumType.STRING`).
* Removing a member unassigns their tasks in that project. Deleting a user removes them from all teams and unassigns their tasks. Deleting a project deletes its tasks.

## 10. Postman

Import the files in [`postman/`](postman):

* `TaskFlow-API.postman_collection.json`: 53 requests in 6 folders (Users, Projects, Members, Tasks, Filtering, Cleanup). Every request has a test in the **Tests** tab, and the collection covers both normal requests and error cases.
* `TaskFlow-local.postman_environment.json` (`baseUrl = http://localhost:8080`)
* `TaskFlow-tomcat.postman_environment.json` (`baseUrl = http://localhost:8080/taskmanager`)

Run the whole collection with **Runner**. It creates its own data, saves the ids into collection variables and deletes everything at the end.

## 11. Project structure

```
src/main/java/com/taskmanager/
├── TaskmanagerApplication.java      # main(), embedded Tomcat
├── ServletInitializer.java          # entry point when deployed as a WAR
├── controller/   UserController, ProjectController, TaskController
├── dto/          UserRequest/Response, ProjectRequest/Response, TaskCreateRequest, TaskUpdateRequest, TaskResponse
├── entity/       User, Project, Task, Priority, TaskStatus
├── exception/    GlobalExceptionHandler, ErrorResponse, ResourceNotFoundException, BadRequestException
├── repository/   UserRepository, ProjectRepository, TaskRepository
└── service/      UserService, ProjectService, TaskService
src/test/java/com/taskmanager/       # MockMvc integration tests (H2)
db/                                  # schema.sql, seed.sql
postman/                             # collection + environments
docs/                                # Word description, PowerPoint, diagrams
```

## 12. Team

| Student | Responsibilities |
|---|---|
| Student A | Database design, entities, repositories, filtering query, Tomcat deployment |
| Student B | Services, controllers, validation, exception handling, Postman collection, documentation |
