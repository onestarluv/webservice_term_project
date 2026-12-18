package org.gomsv.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:board-test;DB_CLOSE_DELAY=-1",
        "board.admin.username=operator",
        "board.admin.password=operator-test-password"
})
@AutoConfigureMockMvc
class PostControllerTest {

    private static final String POST = """
            {"title":"학과 워크숍","content":"금요일에 진행합니다."}
            """;

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    @Test
    void onlyAnApprovedPostAppearsInPublicViews() throws Exception {
        Client student = registerAndLogin("writer");
        long id = create(student);
        mvc.perform(get("/api/posts/" + id)).andExpect(status().isNotFound());
        mvc.perform(post("/api/posts/" + id + "/submit").session(student.session())
                        .header("X-CSRF-TOKEN", student.csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/posts").param("keyword", "워크숍"))
                .andExpect(jsonPath("$.data[?(@.id == " + id + ")]").isEmpty());
        mvc.perform(post("/api/manage/posts/" + id + "/approve").session(student.session())
                        .header("X-CSRF-TOKEN", student.csrf()))
                .andExpect(status().isForbidden());

        Client admin = login(session(null), "operator", "operator-test-password");
        mvc.perform(get("/api/manage/posts").session(admin.session()))
                .andExpect(jsonPath("$.data[?(@.id == " + id + ")].state").value("PENDING"));

        CompletableFuture<Integer> first = CompletableFuture.supplyAsync(() -> approve(admin, id));
        CompletableFuture<Integer> second = CompletableFuture.supplyAsync(() -> approve(admin, id));
        org.assertj.core.api.Assertions.assertThat(java.util.List.of(await(first), await(second)))
                .containsExactlyInAnyOrder(204, 409);

        mvc.perform(get("/api/posts/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.state").value("PUBLISHED"));
        mvc.perform(get("/api/posts").param("keyword", "워크숍"))
                .andExpect(jsonPath("$.data[?(@.id == " + id + ")].title").value("학과 워크숍"));
    }

    @Test
    void anotherStudentCannotSeeOrChangeADraftAndOwnerCanDeleteIt() throws Exception {
        Client owner = registerAndLogin("owner");
        Client other = registerAndLogin("another");
        long id = create(owner);

        mvc.perform(get("/api/mine/" + id).session(other.session())).andExpect(status().isNotFound());
        mvc.perform(put("/api/posts/" + id).session(other.session()).header("X-CSRF-TOKEN", other.csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(POST))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/posts/" + id).session(owner.session())).andExpect(status().isForbidden());
        mvc.perform(put("/api/posts/" + id).session(owner.session()).header("X-CSRF-TOKEN", owner.csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"수정한 제목\",\"content\":\"수정한 본문\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.title").value("수정한 제목"));
        mvc.perform(delete("/api/posts/" + id).session(owner.session()).header("X-CSRF-TOKEN", owner.csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/mine/" + id).session(owner.session())).andExpect(status().isNotFound());
    }

    @Test
    void aRejectedPostCanBeEditedAndSubmittedAgain() throws Exception {
        Client student = registerAndLogin("retrywriter");
        Client admin = login(session(null), "operator", "operator-test-password");
        long id = create(student);
        mvc.perform(post("/api/posts/" + id + "/submit").session(student.session())
                        .header("X-CSRF-TOKEN", student.csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/manage/posts/" + id + "/reject").session(admin.session())
                        .header("X-CSRF-TOKEN", admin.csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/posts/" + id)).andExpect(status().isNotFound());
        mvc.perform(get("/api/mine/" + id).session(student.session()))
                .andExpect(jsonPath("$.data.state").value("REJECTED"));
        mvc.perform(put("/api/posts/" + id).session(student.session()).header("X-CSRF-TOKEN", student.csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(POST))
                .andExpect(status().isOk());
        mvc.perform(post("/api/posts/" + id + "/submit").session(student.session())
                        .header("X-CSRF-TOKEN", student.csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    void blankTitleDoesNotCreateAPostAndAnonymousUserCannotCreate() throws Exception {
        Client visitor = session(null);
        mvc.perform(post("/api/posts").session(visitor.session()).header("X-CSRF-TOKEN", visitor.csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(POST))
                .andExpect(status().isUnauthorized());
        Client student = registerAndLogin("invalidwriter");
        mvc.perform(post("/api/posts").session(student.session()).header("X-CSRF-TOKEN", student.csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"\",\"content\":\"본문\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/mine").session(student.session())).andExpect(jsonPath("$.data").isEmpty());
    }

    private long create(Client client) throws Exception {
        var response = mvc.perform(post("/api/posts").session(client.session())
                        .header("X-CSRF-TOKEN", client.csrf()).contentType(MediaType.APPLICATION_JSON).content(POST))
                .andExpect(status().isCreated()).andReturn().getResponse();
        return json.readTree(response.getContentAsByteArray()).at("/data/id").asLong();
    }

    private int approve(Client admin, long id) {
        try {
            return mvc.perform(post("/api/manage/posts/" + id + "/approve").session(admin.session())
                            .header("X-CSRF-TOKEN", admin.csrf()))
                    .andReturn().getResponse().getStatus();
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    private int await(CompletableFuture<Integer> result)
            throws ExecutionException, InterruptedException, TimeoutException {
        return result.get(10, TimeUnit.SECONDS);
    }

    private Client registerAndLogin(String username) throws Exception {
        Client client = session(null);
        String password = "student-test-password";
        mvc.perform(post("/api/register").session(client.session()).header("X-CSRF-TOKEN", client.csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(java.util.Map.of("username", username, "password", password))))
                .andExpect(status().isCreated());
        return login(client, username, password);
    }

    private Client login(Client client, String username, String password) throws Exception {
        var result = mvc.perform(post("/api/login").session(client.session()).header("X-CSRF-TOKEN", client.csrf())
                        .param("username", username).param("password", password))
                .andExpect(status().isNoContent()).andReturn();
        return session((MockHttpSession) result.getRequest().getSession(false));
    }

    private Client session(MockHttpSession existing) throws Exception {
        var request = get("/api/session");
        if (existing != null) request.session(existing);
        var result = mvc.perform(request).andExpect(status().isOk()).andReturn();
        String csrf = json.readTree(result.getResponse().getContentAsByteArray()).at("/data/csrf").asText();
        return new Client((MockHttpSession) result.getRequest().getSession(false), csrf);
    }

    private record Client(MockHttpSession session, String csrf) {}
}
