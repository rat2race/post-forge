package dev.iamrat.postforge;

import static dev.iamrat.postforge.TestApi.bearer;
import static dev.iamrat.postforge.TestApi.json;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthApiTest {

    @Autowired
    MockMvc mockMvc;

    TestApi api;

    @BeforeEach
    void setUp() {
        api = new TestApi(mockMvc);
    }

    @Test
    void registerThenLoginIssuesAccessToken() throws Exception {
        String name = TestApi.uniqueName();

        api.register(name, name)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.accountId").isNumber());
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("username", name, "password", TestApi.PASSWORD)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isString());
    }

    @Test
    void duplicateUsernameIsConflict() throws Exception {
        String name = TestApi.uniqueName();
        api.register(name, name).andExpect(status().isCreated());

        api.register(name, TestApi.uniqueName())
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("DUPLICATE_USERNAME"));
    }

    @Test
    void duplicateNicknameIsConflict() throws Exception {
        String nickname = TestApi.uniqueName();
        api.register(TestApi.uniqueName(), nickname).andExpect(status().isCreated());

        api.register(TestApi.uniqueName(), nickname)
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("DUPLICATE_NICKNAME"));
    }

    @Test
    void wrongPasswordIsUnauthorized() throws Exception {
        String name = TestApi.uniqueName();
        api.register(name, name).andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("username", name, "password", "Wrong0pass!")))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void invalidRegisterReturnsFirstFieldMessage() throws Exception {
        api.register("ab", TestApi.uniqueName())
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
            .andExpect(jsonPath("$.message").value("아이디는 4-20자여야 합니다"));
    }

    @Test
    void protectedApiWithoutTokenIsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/posts").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void brokenTokenIsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/posts")
                .header(HttpHeaders.AUTHORIZATION, bearer("not-a-jwt"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void actuatorHealthIsPublicButOtherEndpointsNeedBasicAuth() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/prometheus")).andExpect(status().isUnauthorized());
    }
}
