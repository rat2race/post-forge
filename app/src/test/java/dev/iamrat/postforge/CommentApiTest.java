package dev.iamrat.postforge;

import static dev.iamrat.postforge.TestApi.bearer;
import static dev.iamrat.postforge.TestApi.json;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
class CommentApiTest {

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
    void commentsAndRepliesAreListedInWrittenOrder() throws Exception {
        long commentId = api.createCommentId(token, postId, null);
        long replyId = api.createCommentId(token, postId, commentId);

        mockMvc.perform(get("/api/posts/{postId}/comments", postId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.content[0].id").value(commentId))
            .andExpect(jsonPath("$.content[1].id").value(replyId))
            .andExpect(jsonPath("$.content[1].parentId").value(commentId));
    }

    @Test
    void postListCountsComments() throws Exception {
        api.createCommentId(token, postId, null);
        api.createCommentId(token, postId, null);

        mockMvc.perform(get("/api/posts").param("size", "1"))
            .andExpect(jsonPath("$.content[0].id").value(postId))
            .andExpect(jsonPath("$.content[0].commentCount").value(2));
    }

    @Test
    void replyToReplyIsRejected() throws Exception {
        long commentId = api.createCommentId(token, postId, null);
        long replyId = api.createCommentId(token, postId, commentId);

        api.createComment(token, postId, replyId)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("REPLY_DEPTH_EXCEEDED"));
    }

    @Test
    void parentFromAnotherPostIsRejected() throws Exception {
        long otherPostId = api.createPost(token);
        long otherComment = api.createCommentId(token, otherPostId, null);

        api.createComment(token, postId, otherComment)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_COMMENT_PARENT"));
    }

    @Test
    void commentOnMissingPostIsNotFound() throws Exception {
        api.createComment(token, Long.MAX_VALUE, null)
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));
    }

    @Test
    void othersCannotUpdateComment() throws Exception {
        long commentId = api.createCommentId(token, postId, null);
        String other = api.signUpAndLogin();
        String body = json("content", "고친 댓글");

        mockMvc.perform(put("/api/posts/{postId}/comments/{id}", postId, commentId)
                .header(HttpHeaders.AUTHORIZATION, bearer(other))
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/posts/{postId}/comments/{id}", postId, commentId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").value("고친 댓글"));
    }

    @Test
    void commentUnderAnotherPostPathIsNotFound() throws Exception {
        long commentId = api.createCommentId(token, postId, null);
        long otherPostId = api.createPost(token);

        mockMvc.perform(delete("/api/posts/{postId}/comments/{id}", otherPostId, commentId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("COMMENT_NOT_FOUND"));
    }

    @Test
    void deletingCommentRemovesItsReplies() throws Exception {
        long commentId = api.createCommentId(token, postId, null);
        api.createCommentId(token, postId, commentId);

        mockMvc.perform(delete("/api/posts/{postId}/comments/{id}", postId, commentId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/posts/{postId}/comments", postId))
            .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void deletingPostRemovesItsComments() throws Exception {
        api.createCommentId(token, postId, null);

        mockMvc.perform(delete("/api/posts/{id}", postId).header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/posts/{postId}/comments", postId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(0));
    }
}
