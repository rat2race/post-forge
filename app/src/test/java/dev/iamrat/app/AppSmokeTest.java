package dev.iamrat.app;

import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AppSmokeTest extends SmokeTestSupport {

    @Test
    @DisplayName("DB·Redis·메일이 연결되어 헬스 체크가 UP이다")
    void healthIsUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName("토큰 없이 로그인이 필요한 API를 부르면 401 오류 응답이 온다")
    void anonymousRequestGetsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/user/profile"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("입력 규칙을 어기면 400과 입력칸별 메시지가 온다")
    void invalidInputNamesTheField() throws Exception {
        mockMvc.perform(post("/api/posts").header(AUTHORIZATION, bearer(account("validationuser")))
                .contentType(APPLICATION_JSON).content("""
                {"title":"가","content":"본문은 열 글자를 넘깁니다"}"""))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.validation.title").isNotEmpty());
    }

    @Test
    @DisplayName("없는 글을 읽으면 404 오류 응답이 온다")
    void missingPostGetsNotFound() throws Exception {
        mockMvc.perform(get("/api/posts/{postId}", Long.MAX_VALUE))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.error").value("POST_NOT_FOUND"));
    }
}
