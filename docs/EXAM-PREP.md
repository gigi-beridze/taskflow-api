# Exam prep: TaskFlow API

Questions the professor is likely to ask, with short answers and where to find each thing in the code. Laravel and Node comparisons are in *italics*.

---

## 1. Architecture and request flow

**Q: Walk me through what happens on `PUT /api/tasks/5/status?value=DONE`.**
1. Postman sends an HTTP request to Tomcat.
2. Spring's `DispatcherServlet` (the front controller) finds the method mapped to `PUT /api/tasks/{taskId}/status`, which is `TaskController.changeStatus`.
3. Spring binds `5` to `@PathVariable Long taskId` and converts `"DONE"` to `TaskStatus.DONE` (`@RequestParam("value")`).
4. The controller calls `TaskService.changeStatus(5, DONE)`, which runs inside a transaction (`@Transactional`).
5. The service loads the task through `TaskRepository.findById`. If it doesn't exist, it throws `ResourceNotFoundException`, which becomes 404.
6. The service sets the status. On commit, Hibernate runs `UPDATE tasks SET status='DONE' ... WHERE id=5` through the JDBC driver.
7. The entity is mapped to a `TaskResponse` record, and Jackson turns it into JSON with status 200.

*Laravel: route → controller → service → Eloquent → DB.*

**Q: Why the layers?**
Each layer has one job: HTTP (controller), rules (service), data access (repository). That makes the code testable, keeps it from repeating itself, and lets you swap one layer without touching the others.

**Q: What does Tomcat do here?**
It's the servlet container. It listens on port 8080, handles HTTP and threads, and hands requests to Spring's `DispatcherServlet`. During development it's embedded in the app (`./mvnw spring-boot:run`). For deployment, the app is a WAR inside a standalone Tomcat 11.

**Q: How does the WAR start without `main()`?**
`ServletInitializer extends SpringBootServletInitializer`, and Tomcat calls its `configure()`. `spring-boot-starter-tomcat` has `provided` scope, so the WAR doesn't bundle a second Tomcat.

**Q: Why Tomcat 11 and not 10?**
Spring Boot 4 uses Jakarta EE 11 (Servlet 6.1). Tomcat 10 only implements Servlet 6.0.

## 2. Spring core

**Q: What is dependency injection? Where do you use it?**
Instead of a class creating its own dependencies (`new TaskRepository()`), Spring creates them (as beans) and passes them in. We use **constructor injection**: `TaskService(TaskRepository, ProjectService, UserService)`. The benefits are loose coupling, easy testing and `final` fields.
*Laravel: the service container auto-resolving constructor type-hints.*

**Q: What are `@RestController`, `@Service`, `@Repository`?**
Stereotype annotations. Spring finds these classes by scanning the `com.taskmanager` package and creates one bean (a singleton) of each. `@RestController` = `@Controller` + `@ResponseBody`, so return values become JSON.

**Q: What does `@SpringBootApplication` do?**
It combines `@Configuration`, `@EnableAutoConfiguration` and `@ComponentScan`. Auto-configuration sees MySQL and JPA on the classpath and sets up the DataSource, Hibernate and the transaction manager automatically.

**Q: What does `@Transactional` do?**
The method runs in one DB transaction: commit if it succeeds, roll back on a RuntimeException. Changes to loaded entities are saved automatically on commit ("dirty checking"), so no `save()` is needed in `update`. `readOnly = true` on the class is the default for reading methods.
*Laravel: `DB::transaction(fn() => ...)`.*

## 3. JPA / Hibernate / JDBC

**Q: JPA vs Hibernate vs JDBC?**
- **JDBC** is the low-level Java API for sending SQL. `mysql-connector-j` is the MySQL JDBC driver.
- **JPA** is the specification (annotations like `@Entity` and `@ManyToOne`, plus `EntityManager`).
- **Hibernate** is the JPA implementation. It generates SQL and sends it through JDBC.
- **Spring Data JPA** generates repository implementations from interfaces.

The chain: Repository → Hibernate → JDBC → MySQL.
*Laravel: Eloquent (ORM) on top of PDO (driver).*

**Q: Explain your relationships.**

| Relationship | Annotation | DB |
|---|---|---|
| Project ⇄ User (team) | `@ManyToMany` + `@JoinTable("project_members")` on `Project.members` | join table with composite PK (project_id, user_id) |
| Task → Project | `@ManyToOne(optional=false)` + `@JoinColumn("project_id")` | FK NOT NULL |
| Task → User (assignee) | `@ManyToOne` + `@JoinColumn("assignee_id")` | FK nullable |

*Laravel: `belongsToMany`, `belongsTo`.*

**Q: EAGER vs LAZY?**
EAGER loads the related data immediately. LAZY loads it on first access, which needs an open session or transaction. `Project.members` is EAGER (small, and always shown). `Task.project` and `Task.assignee` are LAZY, and the filter query loads them with `JOIN FETCH`. `spring.jpa.open-in-view=false`, so entities are mapped to DTOs inside the service transaction.

**Q: What is the N+1 problem?**
One query loads N tasks, then N more queries load each task's project. `JOIN FETCH` loads everything in one SELECT.

**Q: Why `EnumType.STRING`?**
The default `ORDINAL` stores 0, 1, 2. Reordering the enum would then silently change the meaning of existing rows. `STRING` stores "HIGH".

**Q: How are tables created?**
`spring.jpa.hibernate.ddl-auto=update`: Hibernate compares the entities with the schema and creates or alters tables. The equivalent SQL is in `db/schema.sql` for creating them by hand.

**Q: How does `findAllByProjectIdAndAssigneeId` work without an implementation?**
Spring Data parses the method name and generates `WHERE project_id = ? AND assignee_id = ?`.

## 4. The MySQL challenge (filter)

`TaskRepository.search()`:
```sql
SELECT t FROM Task t
JOIN FETCH t.project p
LEFT JOIN FETCH t.assignee a
WHERE (:projectId IS NULL OR p.id = :projectId)
  AND (:assigneeId IS NULL OR a.id = :assigneeId)
  AND (:status IS NULL OR t.status = :status)
  AND (:priority IS NULL OR t.priority = :priority)
ORDER BY t.id
```
- When a param is missing, it's `NULL`, `:x IS NULL` is true and the condition disappears. One query covers all four combinations of projectId and assigneeId.
- `LEFT JOIN` keeps unassigned tasks. An inner join would drop them.
- `JOIN FETCH` loads the project and assignee in the same SELECT (no N+1).
- Index `idx_tasks_project_assignee(project_id, assignee_id)` lets MySQL find matching rows without scanning the whole table.
- This is JPQL, which uses entity and field names. Hibernate translates it to MySQL SQL.

## 5. REST and HTTP

| Method | Meaning | Our status |
|---|---|---|
| GET | read (safe, idempotent) | 200 |
| POST | create | 201 Created |
| PUT | replace/update (idempotent) | 200 |
| DELETE | delete | 204 No Content |

| Code | When in our API |
|---|---|
| 400 | validation failed, business rule broken, invalid enum/param |
| 404 | id not found, unknown URL |
| 409 | DB constraint violated |
| 500 | unexpected error |

**Path variable vs query param:** `/tasks/{taskId}` identifies the **resource** (`@PathVariable`). `?value=DONE` and `?projectId=1` are **options or filters** (`@RequestParam`).

**Why DTOs instead of returning entities?**
- The API doesn't expose internal fields.
- No infinite JSON recursion through relationships.
- Validation lives on the input shape.
- The DB model can change without breaking clients.
*Laravel: FormRequest + API Resource.*

## 6. Validation and errors

- Request records carry `@NotBlank`, `@Email`, `@Size` and `@NotNull`. `@Valid` on the controller parameter triggers the checks. A failure throws `MethodArgumentNotValidException`.
- `GlobalExceptionHandler` (`@RestControllerAdvice`) has an `@ExceptionHandler` for each exception type. All of them return the same `ErrorResponse` JSON with timestamp, status, error, message, path and fieldErrors.
- Our own exceptions: `ResourceNotFoundException` (404) and `BadRequestException` (400), thrown from services.
- An invalid enum in `?value=FINISHED` throws `MethodArgumentTypeMismatchException` (400, the message lists the allowed values). An invalid enum in the JSON body throws `HttpMessageNotReadableException` (400).

*Laravel: `app/Exceptions/Handler.php`; Express: error middleware.*

## 7. Business rules (where in code)

| Rule | Where |
|---|---|
| Assignee must be a project member, otherwise 400 | `TaskService.requireMember` |
| Duplicate member, 400 | `ProjectService.addMember` |
| Unique e-mail (also on update), 400 | `UserService.create/update` (`existsByEmailAndIdNot`) |
| New task status is TODO | `TaskService.create` |
| Remove member → unassign their tasks in that project | `ProjectService.removeMember` |
| Delete user → leave teams + unassign tasks | `UserService.delete` |
| Delete project → delete its tasks | `ProjectService.delete` |

## 8. Testing and configuration

- Postman: 53 requests. Ids are saved with `pm.collectionVariables.set(...)` and tests are written as `pm.test(...)`.
- JUnit + MockMvc: `TaskFlowApiIntegrationTests` sends HTTP requests to the real controllers on an in-memory H2 database (`src/test/resources/application.properties`).
- Config: `spring.datasource.url=${DB_URL:...}`. Environment variables override the defaults, so switching to the university DB needs no code change and no password ends up in git.

## 9. Demo checklist

1. `brew services start mysql` and `export DB_PASSWORD=...`
2. `./mvnw spring-boot:run` (or start Tomcat with the WAR)
3. Postman: import the collection and the environment, then run the Runner and show 53/53 passing.
4. Show these manually:
   - creating a task
   - assigning an outsider (400)
   - `status?value=DONE`
   - `status?value=FINISHED` (400)
   - the filter `?projectId=&assigneeId=`
5. MySQL Workbench: show the tables and the `project_members` rows.
