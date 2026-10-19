package dev.iamrat.postforge;

import static dev.iamrat.postforge.TestApi.bearer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LikeApiTest {

    @Autowired
    MockMvc mockMvc;

    TestApi api;
    String token;
    long postId;

    @BeforeEach
    void setUp() throws Exception {
        api = new TestApi(mockMvc);
        token = api.signUpAndLogin();
        postId = api.createPost(token);
    }

    @Test
    void likeAndUnlikePost() throws Exception {
        mockMvc.perform(post("/api/posts/{id}/like", postId).header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isLiked").value(true))
            .andExpect(jsonPath("$.likeCount").value(1));
        mockMvc.perform(get("/api/posts/{id}", postId).header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(jsonPath("$.isLiked").value(true))
            .andExpect(jsonPath("$.likeCount").value(1));
        mockMvc.perform(delete("/api/posts/{id}/like", postId).header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isLiked").value(false))
            .andExpect(jsonPath("$.likeCount").value(0));
    }

    @Test
    void anonymousDetailShowsNotLiked() throws Exception {
        mockMvc.perform(post("/api/posts/{id}/like", postId).header(HttpHeaders.AUTHORIZATION, bearer(token)));

        mockMvc.perform(get("/api/posts/{id}", postId))
            .andExpect(jsonPath("$.isLiked").value(false))
            .andExpect(jsonPath("$.likeCount").value(1));
    }

    @Test
    void everyDetailReadIncreasesViews() throws Exception {
        mockMvc.perform(get("/api/posts/{id}", postId)).andExpect(jsonPath("$.views").value(1));
        mockMvc.perform(get("/api/posts/{id}", postId)).andExpect(jsonPath("$.views").value(2));
    }

    @Test
    void commentLikeShowsInList() throws Exception {
        long commentId = api.createCommentId(token, postId, null);

        mockMvc.perform(post("/api/posts/{postId}/comments/{id}/like", postId, commentId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.likeCount").value(1));
        mockMvc.perform(get("/api/posts/{postId}/comments", postId).header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(jsonPath("$.content[0].isLiked").value(true))
            .andExpect(jsonPath("$.content[0].likeCount").value(1));
    }

    @Test
    void likingMissingPostIsNotFound() throws Exception {
        mockMvc.perform(post("/api/posts/{id}/like", Long.MAX_VALUE).header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));
    }

    @Test
    void likingCommentUnderAnotherPostIsNotFound() throws Exception {
        long commentId = api.createCommentId(token, postId, null);
        long otherPostId = api.createPost(token);

        mockMvc.perform(post("/api/posts/{postId}/comments/{id}/like", otherPostId, commentId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("COMMENT_NOT_FOUND"));
    }

    @Test
    void likeWithoutTokenIsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/posts/{id}/like", postId))
            .andExpect(status().isUnauthorized());
    }
}
