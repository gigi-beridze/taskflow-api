package com.taskmanager;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end tests of the REST API: real controllers + services + JPA,
 * running on an in-memory H2 database (see src/test/resources/application.properties).
 * MockMvc sends fake HTTP requests without starting Tomcat (like Laravel's $this->postJson()).
 */
@SpringBootTest
@AutoConfigureMockMvc
class TaskFlowApiIntegrationTests {

    @Autowired
    private MockMvc mvc;

    // ---------- helpers ----------

    private long createUser(String name) throws Exception {
        String email = name.toLowerCase() + "-" + UUID.randomUUID() + "@test.ge";
        return idOf(mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"email\":\"" + email + "\"}"))
                .andExpect(status().isCreated()).andReturn());
    }

    private long createProject(String name) throws Exception {
        return idOf(mvc.perform(post("/api/projects").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"description\":\"test\"}"))
                .andExpect(status().isCreated()).andReturn());
    }

    private long createTask(long projectId, String body) throws Exception {
        return idOf(mvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn());
    }

    private void addMember(long projectId, long userId) throws Exception {
        mvc.perform(post("/api/projects/" + projectId + "/members/" + userId)).andExpect(status().isOk());
    }

    private static long idOf(MvcResult result) throws Exception {
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    // ---------- users ----------

    @Test
    void userCrudAndValidation() throws Exception {
        long id = createUser("Gigi");

        mvc.perform(get("/api/users/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Gigi"));

        mvc.perform(put("/api/users/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Gigi B\",\"email\":\"gigi-updated-" + id + "@test.ge\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Gigi B"));

        mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists());

        mvc.perform(delete("/api/users/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/users/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        String body = "{\"name\":\"Dup\",\"email\":\"dup-" + UUID.randomUUID() + "@test.ge\"}";
        mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("already in use")));
    }

    // ---------- projects & members ----------

    @Test
    void projectMembers() throws Exception {
        long project = createProject("Members");
        long user = createUser("Nino");

        addMember(project, user);
        mvc.perform(post("/api/projects/" + project + "/members/" + user))
                .andExpect(status().isBadRequest());           // already a member

        mvc.perform(get("/api/projects/" + project + "/members"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(user));

        mvc.perform(delete("/api/projects/" + project + "/members/" + user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members", hasSize(0)));

        mvc.perform(post("/api/projects/" + project + "/members/999999"))
                .andExpect(status().isNotFound());
    }

    // ---------- tasks ----------

    @Test
    void createTaskDefaultsToTodo() throws Exception {
        long project = createProject("Defaults");
        long task = createTask(project, "{\"title\":\"First\",\"priority\":\"HIGH\"}");

        mvc.perform(get("/api/tasks/" + task))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.projectId").value(project))
                .andExpect(jsonPath("$.assignee").doesNotExist());
    }

    @Test
    void invalidTaskBodyIsRejected() throws Exception {
        long project = createProject("Invalid");
        mvc.perform(post("/api/projects/" + project + "/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").exists())
                .andExpect(jsonPath("$.fieldErrors.priority").exists());

        mvc.perform(post("/api/projects/" + project + "/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"x\",\"priority\":\"URGENT\"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/projects/999999/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"x\",\"priority\":\"LOW\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void assignRequiresProjectMembership() throws Exception {
        long project = createProject("Assign");
        long member = createUser("Member");
        long outsider = createUser("Outsider");
        addMember(project, member);
        long task = createTask(project, "{\"title\":\"Assign me\",\"priority\":\"MEDIUM\"}");

        mvc.perform(put("/api/tasks/" + task + "/assign/" + outsider))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("not a member")));

        mvc.perform(put("/api/tasks/" + task + "/assign/" + member))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee.id").value(member));

        mvc.perform(delete("/api/tasks/" + task + "/assign"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee").doesNotExist());
    }

    @Test
    void changeStatusWithQueryParam() throws Exception {
        long project = createProject("Status");
        long task = createTask(project, "{\"title\":\"Finish\",\"priority\":\"LOW\"}");

        mvc.perform(put("/api/tasks/" + task + "/status").param("value", "DONE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));

        mvc.perform(put("/api/tasks/" + task + "/status").param("value", "FINISHED"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Allowed values")));

        mvc.perform(put("/api/tasks/" + task + "/status"))
                .andExpect(status().isBadRequest());

        mvc.perform(put("/api/tasks/999999/status").param("value", "DONE"))
                .andExpect(status().isNotFound());
    }

    @Test
    void filterByProjectAndAssignee() throws Exception {
        long p1 = createProject("Filter A");
        long p2 = createProject("Filter B");
        long ana = createUser("Ana");
        long luka = createUser("Luka");
        addMember(p1, ana);
        addMember(p1, luka);
        addMember(p2, ana);

        createTask(p1, "{\"title\":\"A1\",\"priority\":\"HIGH\",\"assigneeId\":" + ana + "}");
        createTask(p1, "{\"title\":\"A2\",\"priority\":\"LOW\",\"assigneeId\":" + luka + "}");
        createTask(p1, "{\"title\":\"A3\",\"priority\":\"LOW\"}");
        createTask(p2, "{\"title\":\"B1\",\"priority\":\"MEDIUM\",\"assigneeId\":" + ana + "}");

        mvc.perform(get("/api/tasks").param("projectId", String.valueOf(p1)))
                .andExpect(jsonPath("$", hasSize(3)));
        mvc.perform(get("/api/tasks").param("assigneeId", String.valueOf(ana)))
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/tasks").param("projectId", String.valueOf(p1)).param("assigneeId", String.valueOf(ana)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("A1"));
        mvc.perform(get("/api/tasks").param("projectId", String.valueOf(p1)).param("priority", "LOW"))
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/projects/" + p2 + "/tasks"))
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void removingMemberUnassignsTasksAndDeletingProjectDeletesTasks() throws Exception {
        long project = createProject("Cleanup");
        long user = createUser("Leaver");
        addMember(project, user);
        long task = createTask(project, "{\"title\":\"T\",\"priority\":\"HIGH\",\"assigneeId\":" + user + "}");

        mvc.perform(delete("/api/projects/" + project + "/members/" + user)).andExpect(status().isOk());
        mvc.perform(get("/api/tasks/" + task)).andExpect(jsonPath("$.assignee").doesNotExist());

        mvc.perform(delete("/api/projects/" + project)).andExpect(status().isNoContent());
        mvc.perform(get("/api/tasks/" + task)).andExpect(status().isNotFound());
    }

    @Test
    void deletingUserUnassignsTheirTasks() throws Exception {
        long project = createProject("User delete");
        long user = createUser("Temp");
        addMember(project, user);
        long task = createTask(project, "{\"title\":\"T\",\"priority\":\"LOW\",\"assigneeId\":" + user + "}");

        mvc.perform(delete("/api/users/" + user)).andExpect(status().isNoContent());
        mvc.perform(get("/api/tasks/" + task))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee").doesNotExist());
        mvc.perform(get("/api/projects/" + project + "/members")).andExpect(jsonPath("$", hasSize(0)));
    }
}
