package dev.iamrat.postforge;

import static dev.iamrat.postforge.TestApi.bearer;
import static dev.iamrat.postforge.TestApi.json;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
class PostApiTest {

    @Autowired
    MockMvc mockMvc;

    TestApi api;
    String token;

    @BeforeEach
    void setUp() throws Exception {
        api = new TestApi(mockMvc);
        token = api.signUpAndLogin();
    }

    @Test
    void createdPostCanBeRead() throws Exception {
        long postId = api.createPost(token, "읽을 글", "읽을 글의 본문입니다. 열 글자 이상.");

        mockMvc.perform(get("/api/posts/{id}", postId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.title").value("읽을 글"))
            .andExpect(jsonPath("$.likeCount").value(0))
            .andExpect(jsonPath("$.isLiked").value(false));
    }

    @Test
    void listShowsNewestFirstWithoutContent() throws Exception {
        long older = api.createPost(token);
        long newer = api.createPost(token);

        mockMvc.perform(get("/api/posts").param("size", "2"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value(newer))
            .andExpect(jsonPath("$.content[1].id").value(older))
            .andExpect(jsonPath("$.content[0].commentCount").value(0))
            .andExpect(jsonPath("$.content[0].content").doesNotExist())
            .andExpect(jsonPath("$.size").value(2));
    }

    @Test
    void searchMatchesTitleOrContent() throws Exception {
        String keyword = "검색" + TestApi.uniqueName();
        long postId = api.createPost(token, keyword + " 제목", "검색되는 글의 본문입니다.");

        mockMvc.perform(get("/api/posts").param("keyword", keyword.toUpperCase()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].id").value(postId));
    }

    @Test
    void outOfRangePagingIsClamped() throws Exception {
        mockMvc.perform(get("/api/posts").param("page", "-3").param("size", "1000").param("sort", "nope,desc"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.page").value(0))
            .andExpect(jsonPath("$.size").value(100));
    }

    @Test
    void missingPostIsNotFound() throws Exception {
        mockMvc.perform(get("/api/posts/{id}", Long.MAX_VALUE))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));
    }

    @Test
    void ownerCanUpdateButOthersAreForbidden() throws Exception {
        long postId = api.createPost(token);
        String other = api.signUpAndLogin();
        String body = json("title", "고친 제목", "content", "고친 본문입니다. 열 글자 이상.");

        mockMvc.perform(put("/api/posts/{id}", postId)
                .header(HttpHeaders.AUTHORIZATION, bearer(other))
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(put("/api/posts/{id}", postId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.title").value("고친 제목"));
    }

    @Test
    void ownerCanDeleteButOthersAreForbidden() throws Exception {
        long postId = api.createPost(token);
        String other = api.signUpAndLogin();

        mockMvc.perform(delete("/api/posts/{id}", postId).header(HttpHeaders.AUTHORIZATION, bearer(other)))
            .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/posts/{id}", postId).header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/posts/{id}", postId))
            .andExpect(status().isNotFound());
    }

    @Test
    void invalidTitleIsBadRequest() throws Exception {
        mockMvc.perform(post("/api/posts")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("title", "a", "content", "본문은 열 글자를 넘깁니다.")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("제목은 2-100자여야 합니다"));
    }

    @Test
    void unsupportedMethodIs405WithAllowHeader() throws Exception {
        mockMvc.perform(put("/api/posts").header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isMethodNotAllowed())
            .andExpect(header().string(HttpHeaders.ALLOW, containsString("GET")))
            .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    void nonJsonBodyIs415() throws Exception {
        mockMvc.perform(post("/api/posts")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.TEXT_PLAIN).content("hello"))
            .andExpect(status().isUnsupportedMediaType())
            .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }
}
