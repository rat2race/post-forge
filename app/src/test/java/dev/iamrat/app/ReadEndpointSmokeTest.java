package dev.iamrat.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.orm.jpa.support.OpenEntityManagerInViewInterceptor;

class ReadEndpointSmokeTest extends SmokeTestSupport {

    @Autowired
    private ApplicationContext context;

    @Test
    @DisplayName("OSIV를 꺼도 게시글·댓글·계정 읽기 API가 모두 200이다")
    void readEndpointsWorkWithoutOpenInView() throws Exception {
        assertThat(context.getBeansOfType(OpenEntityManagerInViewInterceptor.class)).isEmpty();
        String bearer = bearer(account("smokeuser"));

        long postId = createdId(post("/api/posts"), bearer, """
            {"title":"OSIV 확인","content":"영속성 컨텍스트 없이 읽기 확인","tags":["jpa","osiv"]}""");
        long commentId = createdId(post("/api/posts/{postId}/comments", postId), bearer, """
            {"content":"첫 댓글입니다"}""");
        createdId(post("/api/posts/{postId}/comments", postId), bearer, """
            {"parentId":%d,"content":"답글입니다"}""".formatted(commentId));
        mockMvc.perform(post("/api/posts/{postId}/like", postId).header(AUTHORIZATION, bearer));
        mockMvc.perform(post("/api/posts/{postId}/comments/{commentId}/like", postId, commentId).header(AUTHORIZATION, bearer));

        Map<String, Integer> failures = new LinkedHashMap<>();
        for (String path : List.of(
            "/api/posts", "/api/posts/" + postId, "/api/posts/" + postId + "/comments",
            "/api/user/account", "/api/user/profile")) {
            record(failures, path + " (로그인)", mockMvc.perform(get(path).header(AUTHORIZATION, bearer)).andReturn().getResponse().getStatus());
        }
        for (String path : List.of("/api/posts", "/api/posts/" + postId, "/api/posts/" + postId + "/comments")) {
            record(failures, path + " (비로그인)", mockMvc.perform(get(path)).andReturn().getResponse().getStatus());
        }

        assertThat(failures).isEmpty();
    }

    private static void record(Map<String, Integer> failures, String name, int status) {
        if (status != 200) {
            failures.put(name, status);
        }
    }
}
